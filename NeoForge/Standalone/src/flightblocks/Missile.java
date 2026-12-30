package flightblocks;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Every aircraft missile. Flight, guidance, fuze and presentation belong to Flight Blocks.
 */
final class Missile extends Entity {
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(Missile.class,EntityDataSerializers.INT);
    /** Ticks since ignition. Negative before ignition. */
    private static final EntityDataAccessor<Integer> LIT=SynchedEntityData.defineId(Missile.class,EntityDataSerializers.INT);
    /** Length of the smoky part of the burn, from the server's balance file. */
    private static final EntityDataAccessor<Integer> BURN=SynchedEntityData.defineId(Missile.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LOST=SynchedEntityData.defineId(Missile.class,EntityDataSerializers.BOOLEAN);
    private static final TicketType<ChunkPos> PATH=TicketType.create("flightblocks_store",Comparator.comparingLong(ChunkPos::toLong),40);
    private static final byte INTERCEPT=88;
    /** Ticks a lost round may fall before it destroys itself. */
    private static final int FALL=220;
    private static final int AIR_LIFE=1800,STATION_LIFE=3600,GROUND_LIFE=9600,MEMORY=30;
    private static final double STEER=1.1,STEER_LIMIT=140;

    final Weapon weapon;
    private UUID carrier,pilot,contact;
    private MissileFlight flight;
    private BlockPos mark,pin;
    private Vec3 seen,decoy,decoyMotion=Vec3.ZERO,inherited=Vec3.ZERO;
    private boolean practice,flares,chaff;
    private int unseen,coasting,waiting;
    private Drill drill;

    Missile(EntityType<? extends Missile> type,Level level,Weapon weapon){
        super(type,level);
        this.weapon=weapon;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(AGE,0);b.define(LIT,-1);b.define(BURN,60);b.define(LOST,false);
    }
    int age(){return entityData.get(AGE);}
    int lit(){return entityData.get(LIT);}
    int burn(){return entityData.get(BURN);}
    boolean lost(){return entityData.get(LOST);}

    static boolean tracked(Entity e){return e instanceof Kab500||e instanceof Missile;}
    static boolean cruise(Entity e){return e instanceof Missile m&&m.weapon.cruise();}
    static Weapon store(Entity e){return e instanceof Missile m?m.weapon:e instanceof Kab500?Weapon.KAB500:Weapon.STORM;}
    static boolean own(Entity e,Jet j){
        return j.getUUID().equals(e instanceof Missile m?m.carrier:e instanceof Kab500 b?b.source:null);
    }
    /** Fired by a player of the same team. A crew never aims at the rounds of its friends. */
    boolean launchedByAlly(Entity crew){
        if(crew==null||pilot==null)return false;
        if(pilot.equals(crew.getUUID()))return true;
        var shooter=level().getPlayerByUUID(pilot);
        return shooter!=null&&crew.isAlliedTo(shooter);
    }
    static Entity resolve(ServerLevel world,int id){
        return world.getEntity(id);
    }

    static Entity launch(Jet jet,int slot,int index,Entity target,BlockPos mark){
        var level=(ServerLevel)jet.level();
        var w=jet.systems.slots[slot];
        var mount=w.storePosition(jet.variant,slot,index,jet.speed());
        if(jet.variant==FlightBlocks.F22)mount=mount.add(0,-.78,0);
        var pos=jet.position().add(Jet.transform(mount,Jet.attitude(jet.getYRot(),jet.getXRot(),jet.roll)));
        if(w==Weapon.KAB500)return Kab500.drop(level,jet,pos,mark);
        // Last gate for every caller, before spawning or consuming a store.
        if(w.cruise()){
            if(mark==null||jet.bot!=null||!level.getWorldBorder().isWithinBounds(mark)||!LaunchCourse.allows(w,jet,mark))return null;
        }else if(target==null)return null;
        var m=FlightBlocks.MISSILES.get(w).get().create(level);
        if(m==null)return null;
        var profile=MissileProfile.of(w);
        m.carrier=jet.getUUID();
        if(jet.getFirstPassenger() instanceof ServerPlayer p){
            m.pilot=p.getUUID();
            m.getPersistentData().putUUID("FlightBlocksPilot",m.pilot);
        }
        m.practice=jet.bot!=null;
        m.moveTo(pos.x,pos.y,pos.z,jet.getYRot(),w.cruise()?0:jet.getXRot());
        m.entityData.set(BURN,profile.burn());
        if(w.cruise())m.mark=m.pin=mark.immutable();
        else m.contact=target.getUUID();
        if(m.practice){
            m.inherited=jet.getDeltaMovement();
            m.setDeltaMovement(m.inherited.add(jet.getLookAngle().scale(.15)));
        }else{
            m.flight=new MissileFlight(profile,pos,jet.getLookAngle(),jet.flightVelocity(),w.airRange());
            m.setDeltaMovement(m.flight.velocity);
        }
        if(!level.addFreshEntity(m))return null;
        Keeper.add(level,m);
        return m;
    }

    /** Leaves a launch tube of a ground station. The station has to guide it until the hit. */
    static Missile launch(Vehicle station,Weapon w,Vec3 pos,Vec3 direction,Entity target,ServerPlayer gunner){
        var level=(ServerLevel)station.level();
        var m=FlightBlocks.MISSILES.get(w).get().create(level);
        if(m==null)return null;
        var profile=MissileProfile.of(w);
        m.carrier=station.getUUID();
        if(gunner!=null){
            m.pilot=gunner.getUUID();
            m.getPersistentData().putUUID("FlightBlocksPilot",m.pilot);
        }
        m.contact=target.getUUID();
        m.flight=new MissileFlight(profile,pos,direction,station.getDeltaMovement(),w.airRange());
        m.moveTo(pos.x,pos.y,pos.z,(float)Math.toDegrees(Math.atan2(-direction.x,direction.z)),
            (float)-Math.toDegrees(Math.atan2(direction.y,direction.horizontalDistance())));
        m.entityData.set(BURN,profile.burn());
        m.setDeltaMovement(m.flight.velocity);
        if(!level.addFreshEntity(m))return null;
        Keeper.add(level,m);
        return m;
    }
    UUID pilot(){return pilot;}
    UUID carrier(){return carrier;}
    boolean practice(){return practice;}
    BlockPos mark(){return mark;}

    // Visible in every chunk state, like a flying projectile above unloaded land. Rounds
    // in the air are not written to disk, so no half-flown missile appears after a restart.
    @Override public boolean isAlwaysTicking(){return true;}
    @Override public boolean shouldBeSaved(){return false;}
    @Override public boolean isPickable(){return !practice;}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<640*640;}
    @Override protected void addAdditionalSaveData(CompoundTag t){}
    @Override protected void readAdditionalSaveData(CompoundTag t){}

    @Override public boolean hurt(DamageSource source,float amount){
        if(level().isClientSide||isRemoved()||practice||amount<=0||isInvulnerableTo(source))return false;
        // The carrier and its wing store may share one blast on release.
        if(age()<4)return false;
        shootDown();
        return true;
    }
    /** Destroyed in flight: debris and a small air burst, without a warhead crater. */
    void shootDown(){
        if(isRemoved()||!(level() instanceof ServerLevel world))return;
        world.broadcastEntityEvent(this,INTERCEPT);
        Vec3 at=position();
        discard();
        if(drill!=null)drill.report(world,"Сбита ",track());
        MissileBlast.show(world,at,2.4f,MissileBlast.INTERCEPT,getDeltaMovement());
    }
    @Override public void handleEntityEvent(byte event){
        if(event==INTERCEPT&&level().isClientSide)ClientFx.wreck(this);
        else super.handleEntityEvent(event);
    }

    // The client follows the last server position and extrapolates through a late packet.
    private Vec3 net;
    private float netYaw,netPitch;
    private int stale;
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps){
        net=new Vec3(x,y,z);netYaw=yaw;netPitch=pitch;stale=0;
    }
    private Object wake; // MissileFx.Wake, untyped so that a dedicated server never loads it
    @Override public void tick(){
        super.tick();
        if(!level().isClientSide)return; // The keeper drives the server side in every chunk state.
        follow();
        if(wake==null)wake=ClientFx.wake();
        ClientFx.sample(this,wake);
    }
    private static final class ClientFx {
        static Object wake(){return new MissileFx.Wake();}
        static void wreck(Missile m){MissileShard.scatter(m);MissileHulk.drop(m);}
        static void sample(Missile m,Object wake){
            if(!Tactical.replaced(m.getId()))
                ((MissileFx.Wake)wake).sample(m.weapon,m.age(),m.lit(),m.burn(),m.position(),m.getYRot(),m.getXRot(),m.lost());
        }
    }
    /** Roll for the eye, in degrees. Winged rounds bank into a turn, slim ones spin. Guidance knows nothing of it. */
    float bank,oldBank;
    private void roll(float yaw){
        oldBank=bank;
        if(lit()<0)return;
        float spin=weapon.spin();
        if(spin>0){
            // A dying round spins down.
            bank+=spin*Math.min(1,lit()/18f)*(lost()?.35f:1);
            if(bank>360){bank-=360;oldBank-=360;}
        }else if(weapon.cruise()){
            float turn=Mth.wrapDegrees(yaw-getYRot());
            float lean=weapon.lean();
            // A nimble round snaps into the turn, a heavy one rolls in slowly.
            bank+=(Math.clamp(turn*lean*.27f,-lean,lean)-bank)*(.05f+lean*.0024f);
        }
    }
    private void follow(){
        if(net==null)return;
        roll(stale==0?netYaw:getYRot());
        Vec3 before=position();
        if(stale==0){
            setPos(net);
            setRot(netYaw,netPitch);
            setDeltaMovement(position().subtract(before));
        }else if(stale<4)setPos(before.add(getDeltaMovement()));
        stale++;
    }

    private void drive(ServerLevel world){
        if(isRemoved())return;
        if(!practice&&flight==null&&drill==null){discard();return;}
        setOldPosAndRot();
        int age=age()+1;
        entityData.set(AGE,age);
        if(practice){training(world,age);return;}
        if(drill!=null){drill.fly(world,age);return;}
        if(age>(weapon.cruise()?GROUND_LIFE:weapon.station()?STATION_LIFE:AIR_LIFE)||flight.pos.y<world.getMinBuildHeight()-16
                ||!world.getWorldBorder().isWithinBounds(BlockPos.containing(flight.pos))){discard();return;}
        if(weapon.cruise())surface(world);
        else air(world);
    }
    /** True position of the round, also while the entity waits at the edge of unloaded land. */
    Vec3 track(){return level().isClientSide?position():drill!=null?drill.at:flight==null?position():flight.pos;}
    private void apply(ServerLevel world,Vec3 next){
        // Entity.setPos loads the chunk below and would hold the whole server until it is generated.
        if(ready(world,(int)Math.floor(next.x),(int)Math.floor(next.z)))setPos(next);
        setDeltaMovement(flight.velocity);
        Vec3 n=flight.attitude();
        setRot((float)Math.toDegrees(Math.atan2(-n.x,n.z)),(float)-Math.toDegrees(Math.atan2(n.y,n.horizontalDistance())));
        entityData.set(LIT,flight.lit);
    }

    // ---- Air to air

    private static Vec3 center(Entity e){
        // A missile over unloaded land flies on while its entity waits at the edge.
        return e instanceof Missile m?m.track():e instanceof Jet?e.position().add(0,Jet.AXIS,0):e.getBoundingBox().getCenter();
    }
    private Vec3 motion(Entity e,Vec3 now){
        Vec3 step=seen==null?e.getDeltaMovement():now.subtract(seen);
        return step.lengthSqr()<144?step:Vec3.ZERO;
    }
    private void air(ServerLevel world){
        int age=age();
        var profile=flight.profile;
        Entity target=contact==null?null:world.getEntity(contact);
        if(target!=null&&!target.isAlive())target=null;
        Jet source=carrier!=null&&world.getEntity(carrier) instanceof Jet j&&j.isAlive()?j:null;
        Vec3 now=target==null?null:center(target),motion=now==null?Vec3.ZERO:motion(target,now);
        boolean guided=target!=null&&coasting==0;

        if(guided&&target instanceof Jet jet)countermeasures(world,jet,now,motion);
        if(guided&&weapon.mode==Weapon.Mode.SARH&&!weapon.role().independent(age)&&decoy==null){
            boolean held=weapon.station()?carrier!=null&&world.getEntity(carrier) instanceof Vehicle v&&v.air!=null&&v.air.guides(target)
                :source!=null&&source.systems.tracking(contact,target.getId());
            unseen=held?0:unseen+1;
            // Inertial memory bridges a short break of the carrier's lock.
            if(unseen>MEMORY)guided=false;
        }
        if(guided&&flight.released()&&decoy==null&&AirRound.passed(flight.velocity.subtract(motion),now.subtract(flight.pos),age)
                &&now.distanceToSqr(flight.pos)>16*16)guided=false;
        if(guided&&flight.exhausted())guided=false;
        if(!guided&&coasting==0){
            coasting=1;
            entityData.set(LOST,true);
            var crew=weapon.station()?shooter(world):source!=null&&source.getFirstPassenger() instanceof ServerPlayer p?p:null;
            if(crew!=null)
                crew.displayClientMessage(Component.translatable("flightblocks.ui.trackLost",weapon.label),true);
        }
        Vec3 from=flight.pos;
        if(coasting>0)flight.coast();
        else if(decoy!=null){
            decoy=decoy.add(decoyMotion);
            decoyMotion=decoyMotion.scale(.9).add(0,-.012,0);
            flight.air(decoy,decoyMotion);
        }else{
            // Radar memory extrapolates the last known track.
            Vec3 lead=unseen>0?motion.scale(.6):motion;
            // The target already moved this tick, the missile has not.
            flight.air(now.subtract(motion),lead);
            if(target instanceof Jet jet)warn(jet);
        }
        Vec3 to=flight.pos;
        if(!moveClear(world,from,to))return;
        if(decoy!=null&&decoy.distanceToSqr(to)<36&&coasting==0){
            burst(world,to);
            return;
        }
        if(target!=null&&flight.released()&&fuze(world,target,now,motion,from,to)){seen=now;return;}
        seen=now;
        apply(world,to);
        // Out of range the round is spent: it falls like one that lost its target.
        if(coasting==0&&flight.travelled>weapon.airRange()){coasting=1;entityData.set(LOST,true);}
        if(coasting>0&&++coasting>FALL)burst(world,to);
    }

    /** One roll per salvo, so holding the key does not guarantee an escape. */
    private void countermeasures(ServerLevel world,Jet jet,Vec3 at,Vec3 motion){
        boolean hot=jet.systems.flareTicks>0,foil=jet.systems.chaffTicks>0;
        boolean fresh=weapon.mode==Weapon.Mode.IR?hot&&!flares:foil&&!chaff;
        flares=hot;chaff=foil;
        if(!fresh||decoy!=null||!flight.released())return;
        double distance=at.distanceTo(flight.pos);
        double resistance=weapon.mode==Weapon.Mode.IR?flight.profile.flareResistance():flight.profile.chaffResistance();
        if(world.random.nextDouble()>=MissileFlight.seduction(resistance,distance,flight.nose,motion))return;
        decoy=at.add(0,-.6,0);
        decoyMotion=motion.scale(.45).add(0,-.16,0);
    }
    private boolean fuze(ServerLevel world,Entity target,Vec3 now,Vec3 motion,Vec3 from,Vec3 to){
        // Sweep in the frame of the target. Both move several blocks during a tick.
        Vec3 start=from.add(motion);
        if(start.distanceToSqr(now)>40*40&&to.distanceToSqr(now)>40*40)return false;
        if(target instanceof Jet jet){
            double entry=AirRound.firstContact(PlaneCollision.partsOf(jet),start,to);
            boolean direct=entry<=1;
            Vec3 point=direct?start.lerp(to,entry):closest(start,to,now);
            boolean nearby=!direct&&jet.getBoundingBox().distanceToSqr(point)<=6.25
                &&(point.distanceToSqr(to)>1e-4||to.subtract(now).dot(flight.velocity.subtract(motion))>=0);
            if(!direct&&!nearby)return false;
            if(carrier!=null&&carrier.equals(jet.getUUID()))return false;
            tell(world,point);
            strike(world,jet,point,direct,nearby,start.subtract(to));
            return true;
        }
        // A radio fuze and a rod warhead reach further than the small seeker rounds.
        var box=target.getBoundingBox();
        if(target instanceof Missile m)box=box.move(m.track().subtract(m.position()));
        box=box.inflate(weapon.station()?2.6:1.1);
        Vec3 point=box.contains(start)?start:box.clip(start,to).orElse(null);
        if(point==null)return false;
        tell(world,point); // while the target still exists
        if(target instanceof Missile other)other.shootDown();
        else if(target instanceof Kab500||target instanceof VehicleRound)target.discard();
        else{
            target.hurt(world.damageSources().explosion(this,shooter(world)),100);
        }
        burst(world,point);
        return true;
    }
    /** The crew of a launcher cannot see a hit thousands of blocks away. */
    private void tell(ServerLevel world,Vec3 at){
        if(!weapon.station()||!(world.getEntity(carrier) instanceof Vehicle v)||!(v.getFirstPassenger() instanceof ServerPlayer p))return;
        p.displayClientMessage(Component.translatable("flightblocks.sam.hit",Math.round(at.distanceTo(v.position()))),true);
        // The camera shows the burst only if this was the target on its screen.
        if(contact!=null&&world.getEntity(v.target()) instanceof Entity e&&e.getUUID().equals(contact))
            PacketDistributor.sendToPlayer(p,new Fleet.Signal(v.getId(),at,FleetAudio.HIT));
    }
    private static Vec3 closest(Vec3 a,Vec3 b,Vec3 p){
        Vec3 d=b.subtract(a);
        double t=d.lengthSqr()<1e-9?0:Math.clamp(p.subtract(a).dot(d)/d.lengthSqr(),0,1);
        return a.add(d.scale(t));
    }
    private ServerPlayer shooter(ServerLevel world){
        return pilot!=null&&world.getPlayerByUUID(pilot) instanceof ServerPlayer p?p:null;
    }
    private void strike(ServerLevel world,Jet jet,Vec3 point,boolean direct,boolean nearby,Vec3 path){
        var player=shooter(world);
        var crew=jet.getFirstPassenger();
        discard();
        MissileBlast.show(world,point,flight.profile.power(),MissileBlast.AIR,flight.velocity);
        if(jet.isInvulnerable()||player!=null&&(jet.isInvulnerableTo(player.damageSources().playerAttack(player))
                ||player.isAlliedTo(jet)||crew!=null&&(player.isAlliedTo(crew)
                ||crew instanceof Player other&&(!player.server.isPvpAllowed()||!player.canHarmPlayer(other)))))return;
        float hull=jet.systems.hull;
        jet.impact(point,AirRound.remainingDamage(hull,hull,direct,nearby),player,path,true);
    }
    private void burst(ServerLevel world,Vec3 at){
        discard();
        MissileBlast.show(world,at,flight.profile.power(),MissileBlast.AIR,flight.velocity);
    }
    /** Terrain collision of an air round. Never touches an unloaded chunk. */
    private boolean moveClear(ServerLevel world,Vec3 from,Vec3 to){
        var hit=clip(world,from,to);
        if(hit==null)return true;
        discard();
        MissileBlast.ground(world,this,hit.getLocation(),flight.velocity,flight.profile.power()*.8f,0,shooter(world));
        return false;
    }

    // ---- Air to surface

    private void surface(ServerLevel world){
        Vec3 goal=mark.getCenter();
        load(world,goal);
        Vec3 from=flight.pos;
        double remaining=goal.distanceTo(from);
        // Hold the last leg until the target area can take an explosion.
        if(remaining<flight.speed*4&&!ready(world,mark.getX(),mark.getZ())&&++waiting<200)return;
        flight.ground(goal,(x,z)->{
            int bx=(int)Math.floor(x),bz=(int)Math.floor(z);
            return ready(world,bx,bz)?world.getHeight(Heightmap.Types.MOTION_BLOCKING,bx,bz):Double.NaN;
        });
        Vec3 to=flight.pos;
        var hit=clip(world,from,to);
        Vec3 impact=hit==null?null:hit.getLocation();
        Vec3 end=impact==null?to:impact;
        if(flight.released()){
            Entity struck=struck(world,from,end);
            if(struck!=null)impact=struck.getBoundingBox().inflate(.3).clip(from,end).orElse(center(struck));
        }
        if(impact==null&&flight.released()&&closest(from,to,goal).distanceToSqr(goal)<.9)impact=goal;
        if(impact!=null){
            discard();
            MissileBlast.ground(world,this,impact,flight.velocity,flight.profile.power(),flight.profile.penetration(),shooter(world));
            return;
        }
        apply(world,to);
    }
    private Entity struck(ServerLevel world,Vec3 from,Vec3 to){
        if(!ready(world,(int)Math.floor(to.x),(int)Math.floor(to.z)))return null;
        Entity best=null;
        double nearest=Double.MAX_VALUE;
        for(var e:world.getEntities(this,new AABB(from,to).inflate(1),e->e.isAlive()&&e.isPickable()&&!e.isSpectator())){
            if(e.getUUID().equals(carrier)||e.getUUID().equals(pilot)||e.getRootVehicle().getUUID().equals(carrier)||e instanceof Missile)continue;
            var box=e.getBoundingBox().inflate(.3);
            var point=box.contains(from)?Optional.of(from):box.clip(from,to);
            if(point.isPresent()&&point.get().distanceToSqr(from)<nearest){
                nearest=point.get().distanceToSqr(from);
                best=e;
            }
        }
        return best;
    }
    // Short tickets run ahead of the missile and wait for nothing. Without them the
    // terrain-following part would fly blind over land that is saved but not loaded.
    private void load(ServerLevel world,Vec3 goal){
        if(age()%4!=1)return;
        var cache=world.getChunkSource();
        Vec3 delta=goal.subtract(flight.pos);
        double flat=Math.hypot(delta.x,delta.z);
        double reach=Math.min(flat,flight.profile.jet()?192:112);
        for(double s=0;s<=reach;s+=16){
            var chunk=new ChunkPos(BlockPos.containing(flight.pos.x+delta.x/Math.max(1,flat)*s,0,flight.pos.z+delta.z/Math.max(1,flat)*s));
            cache.addRegionTicket(PATH,chunk,0,chunk);
        }
        // Entity ticking near the pin, so vehicles there take part in the hit test.
        if(flat<420){
            var chunk=new ChunkPos(mark);
            cache.addRegionTicket(PATH,chunk,2,chunk);
        }
    }
    /** TV guidance of the Kh-59M. The operator shifts the aim point relative to the picture. */
    void steer(ServerPlayer player,int right,int forward){
        if(weapon!=Weapon.KH59M||flight==null||!player.getUUID().equals(pilot)||flight.lit<0)return;
        right=Integer.signum(right);forward=Integer.signum(forward);
        if(right==0&&forward==0)return;
        double length=Math.max(1e-3,Math.hypot(flight.nose.x,flight.nose.z));
        double fx=flight.nose.x/length,fz=flight.nose.z/length;
        aimX+=(fx*forward-fz*right)*STEER;aimZ+=(fz*forward+fx*right)*STEER;
        double off=Math.hypot(aimX,aimZ);
        if(off>STEER_LIMIT){aimX*=STEER_LIMIT/off;aimZ*=STEER_LIMIT/off;}
        int x=pin.getX()+(int)Math.round(aimX),z=pin.getZ()+(int)Math.round(aimZ);
        var world=(ServerLevel)level();
        if(!world.getWorldBorder().isWithinBounds(new BlockPos(x,0,z)))return;
        int y=ready(world,x,z)?world.getHeight(Heightmap.Types.WORLD_SURFACE,x,z):mark.getY();
        mark=new BlockPos(x,y,z);
        player.displayClientMessage(Component.translatable("flightblocks.ui.tvAim",mark.getX(),mark.getY(),mark.getZ()),true);
    }
    private double aimX,aimZ;

    /** Level.hasChunk already says yes while a chunk is still loading, and the next read blocks the server. */
    private static boolean ready(ServerLevel world,int x,int z){return world.getChunkSource().getChunkNow(x>>4,z>>4)!=null;}
    private BlockHitResult clip(ServerLevel world,Vec3 from,Vec3 to){
        int x0=(int)Math.floor(Math.min(from.x,to.x))>>4,x1=(int)Math.floor(Math.max(from.x,to.x))>>4;
        int z0=(int)Math.floor(Math.min(from.z,to.z))>>4,z1=(int)Math.floor(Math.max(from.z,to.z))>>4;
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)if(!ready(world,x<<4,z<<4))return null;
        var hit=world.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,
            weapon.cruise()?ClipContext.Fluid.ANY:ClipContext.Fluid.NONE,this));
        return hit.getType()==HitResult.Type.MISS?null:hit;
    }

    // ---- Targets for air defence

    /** A harmless target that flies a straight level line over the point it was ordered for. It has no guidance and no warhead. */
    private final class Drill {
        private final Vec3 over,step;
        private final UUID watcher;
        private final int life;
        private Vec3 at;
        Drill(Vec3 over,Vec3 at,Vec3 step,UUID watcher,int life){this.over=over;this.at=at;this.step=step;this.watcher=watcher;this.life=life;}
        void fly(ServerLevel world,int age){
            Vec3 from=at,to=at.add(step);
            if(age>life||clip(world,from,to)!=null){
                discard();
                report(world,age>life?"Прошла мимо ":"Врезалась в землю ",from);
                return;
            }
            at=to;
            if(ready(world,(int)Math.floor(to.x),(int)Math.floor(to.z)))setPos(to);
            setDeltaMovement(step);
            // The motor burns all the way, so the target stays easy to see.
            entityData.set(LIT,Math.min(age,Math.max(1,burn()/2)));
        }
        void report(ServerLevel world,String what,Vec3 where){
            if(watcher!=null&&world.getPlayerByUUID(watcher) instanceof ServerPlayer p)
                p.sendSystemMessage(Component.literal("Цель "+weapon.label+": "+what.toLowerCase(java.util.Locale.ROOT).trim()+", "+Math.round(where.distanceTo(over))+" бл."));
        }
    }
    static double drillSpeed(Weapon w){return Math.min(6,MissileProfile.of(w).top());}
    /** Starts test targets ahead of the point, side by side, on the way over it. Returns how many got into the air. */
    static int drill(ServerLevel world,Weapon w,Vec3 over,float yaw,int distance,int height,int count,ServerPlayer watcher){
        Vec3 ahead=Vec3.directionFromRotation(0,yaw),side=Vec3.directionFromRotation(0,yaw+90),step=ahead.scale(-drillSpeed(w));
        // Clear the hills that are loaded along the way.
        double y=over.y+height;
        for(int d=-distance/2;d<=distance;d+=8){
            Vec3 p=over.add(ahead.scale(d));
            int x=(int)Math.floor(p.x),z=(int)Math.floor(p.z);
            if(ready(world,x,z))y=Math.max(y,world.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z)+12);
        }
        int started=0;
        for(int i=0;i<count;i++){
            Vec3 at=over.add(ahead.scale(distance+i%2*18)).add(side.scale((i-(count-1)/2.)*16));
            at=new Vec3(at.x,y+i%3*6,at.z);
            if(!world.getWorldBorder().isWithinBounds(BlockPos.containing(at)))continue;
            var m=FlightBlocks.MISSILES.get(w).get().create(world);
            if(m==null)continue;
            m.drill=m.new Drill(over,at,step,watcher==null?null:watcher.getUUID(),(int)Math.ceil(distance*1.6/drillSpeed(w)));
            m.moveTo(at.x,at.y,at.z,yaw+180,0);
            m.entityData.set(BURN,MissileProfile.of(w).burn());
            m.setDeltaMovement(step);
            if(!world.addFreshEntity(m))continue;
            Keeper.add(world,m);
            started++;
        }
        return started;
    }
    static int clearDrills(ServerLevel world){
        int n=0;
        for(var m:List.copyOf(Keeper.ROUNDS.getOrDefault(world,List.of())))if(m.drill!=null&&!m.isRemoved()){m.discard();n++;}
        return n;
    }

    // ---- Shared warnings and training rounds

    private void warn(Jet target){
        target.systems.incoming=10;
        Vec3 at=track();
        target.systems.scope.ping(at.x-target.getX(),at.z-target.getZ(),target.getYRot(),true);
        if(weapon.mode==Weapon.Mode.IR)target.systems.incomingIR=10;
    }
    // Slow, harmless rounds of the training bots. No blast and no chunk loading.
    private void training(ServerLevel world,int age){
        if(coasting>0){glide(world);return;}
        if(!(world.getEntity(carrier) instanceof Jet source)||source.bot==null||!source.bot.active()
                ||!(world.getEntity(contact) instanceof Jet target)||!target.isAlive()){discard();return;}
        entityData.set(LIT,age-AirRole.RELEASE);
        Vec3 offset=target.position().add(0,Jet.AXIS,0).subtract(position());
        boolean held=weapon.role().independent(age)||source.systems.tracking(contact,target.getId());
        if(weapon.mode.lost(held,target.systems.flareTicks>0)
                ||AirRound.passed(getDeltaMovement().subtract(inherited),offset,age)){
            entityData.set(LOST,true);
            coasting=1;
            glide(world);
            return;
        }
        warn(target);
        Vec3 step=AirRound.practiceStep(weapon.role(),inherited,getDeltaMovement(),offset,age);
        Vec3 next=position().add(step);
        if(age>150||clip(world,position(),next)!=null){discard();return;}
        Vec3 direction=step.subtract(inherited);
        setRot((float)Math.toDegrees(Math.atan2(-direction.x,direction.z)),
            (float)-Math.toDegrees(Math.atan2(direction.y,direction.horizontalDistance())));
        setDeltaMovement(step);
        boolean hit=target.getBoundingBox().inflate(.25).clip(position(),next).isPresent()
            ||target.getBoundingBox().contains(next);
        setPos(next);
        if(hit){
            target.systems.mission.practiceHit(source);
            if(target.getFirstPassenger() instanceof ServerPlayer p)
                Avionics.note(p,"Учебное попадание • "+weapon.label);
            discard();
        }
    }
    private void glide(ServerLevel world){
        Vec3 motion=getDeltaMovement(),next=position().add(motion);
        if(coasting++>30||motion.lengthSqr()<.001||clip(world,position(),next)!=null){discard();return;}
        setPos(next);
        setDeltaMovement(motion.scale(.98).add(0,-.015,0));
    }

    /** Drives all rounds of a level once per tick, whether or not their chunk ticks entities. */
    @EventBusSubscriber(modid="flightblocks")
    static final class Keeper {
        private static final Map<ServerLevel,List<Missile>> ROUNDS=new WeakHashMap<>();
        static void add(ServerLevel level,Missile m){ROUNDS.computeIfAbsent(level,k->new ArrayList<>()).add(m);}
        @SubscribeEvent public static void tick(LevelTickEvent.Post event){
            if(!(event.getLevel() instanceof ServerLevel level))return;
            var rounds=ROUNDS.get(level);
            if(rounds==null||rounds.isEmpty())return;
            for(var m:List.copyOf(rounds)){
                try{m.drive(level);}
                catch(RuntimeException ex){
                    System.getLogger("flightblocks").log(System.Logger.Level.ERROR,"Missile "+m.weapon.id,ex);
                    m.discard();
                }
            }
            rounds.removeIf(Entity::isRemoved);
        }
        @SubscribeEvent public static void unload(LevelEvent.Unload event){
            if(event.getLevel() instanceof ServerLevel level)ROUNDS.remove(level);
        }
    }
}
