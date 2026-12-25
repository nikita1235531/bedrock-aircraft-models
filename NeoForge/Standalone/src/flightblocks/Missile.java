package flightblocks;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/** Flight Blocks stores are ordinary tracked entities, including during camera handoff. */
final class Missile extends Entity {
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(Missile.class,EntityDataSerializers.INT);
    private static final TicketType<Integer> PATH=TicketType.create("flightblocks_store",Integer::compare,14);
    final Weapon weapon;
    UUID pilot;
    private UUID carrier,contact;
    private Vec3 start;
    private Vec3[] separation;
    private BlockPos mark;
    private boolean practice;
    private int coastTicks;
    private Vec3 inherited=Vec3.ZERO;
    private double travelled;
    private int waiting;
    private static final byte INTERCEPT=88;
    private LaunchTrail trail;

    @Override public void handleEntityEvent(byte event){
        if(event==INTERCEPT&&level().isClientSide)MissileShard.scatter(this);
        else super.handleEntityEvent(event);
    }

    Missile(EntityType<? extends Missile> type,Level world,Weapon weapon){
        super(type,world);
        this.weapon=weapon;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(AGE,0);}
    int age(){return entityData.get(AGE);}
    static boolean tracked(Entity e){return e instanceof Kab500||e instanceof Missile;}
    static Weapon store(Entity e){return e instanceof Missile m?m.weapon:Weapon.KAB500;}
    static boolean own(Entity e,Jet j){
        return j.getUUID().equals(e instanceof Missile m?m.carrier:e instanceof Kab500 b?b.source:null);
    }
    static Entity resolve(ServerLevel world,int id){return world.getEntity(id);}

    static Entity launch(Jet jet,int slot,int index,Entity target,BlockPos mark){
        var level=(ServerLevel)jet.level();
        var w=jet.systems.slots[slot];
        // Last gate for every caller, before spawning or consuming a store.
        if(!LaunchCourse.allows(w,jet,mark))return null;
        var mount=w.storePosition(jet.variant,slot,index,jet.speed());
        if(jet.variant==FlightBlocks.F22)mount=mount.add(0,-.78,0);
        var pos=jet.position().add(Jet.transform(mount,Jet.attitude(jet.getYRot(),jet.getXRot(),jet.roll)));
        if(w==Weapon.KAB500)return Kab500.drop(level,jet,pos,mark);
        if(w.cruise()){
            if(mark==null||jet.bot!=null||level.isOutsideBuildHeight(mark)||!level.getWorldBorder().isWithinBounds(mark))return null;
        }else if(target==null||!jet.systems.valid(target))return null;
        var m=FlightBlocks.MISSILES.get(w).get().create(level);
        if(m==null)return null;
        m.carrier=jet.getUUID();
        if(jet.getFirstPassenger()!=null)m.pilot=jet.getFirstPassenger().getUUID();
        m.practice=jet.bot!=null;
        if(m.practice){
            m.inherited=jet.getDeltaMovement();
            m.setDeltaMovement(m.inherited.add(jet.getLookAngle().scale(.15)));
        }
        m.start=pos;
        if(w.cruise()){
            m.mark=mark.immutable();
            m.separation=MissileMotion.separation(w,pos,jet.getLookAngle(),jet.getDeltaMovement());
            int last=m.separation.length-1;
            m.start=m.separation[last].add(0,-MissileMotion.fall(w,last),0);
        }
        else m.contact=target.getUUID();
        m.moveTo(pos.x,pos.y,pos.z,jet.getYRot(),jet.getXRot());
        return level.addFreshEntity(m)?m:null;
    }

    private boolean decoy(Jet target){
        return weapon.mode==Weapon.Mode.SARH&&target.systems.chaffTicks>0;
    }
    private void warn(Jet target){
        var state=target.systems;
        int urgency=distanceToSqr(target)<10000?3:distanceToSqr(target)<90000?2:distanceToSqr(target)<490000?1:0;
        if(state.warningTick!=level().getGameTime()||urgency>=state.urgency){
            state.warningTick=level().getGameTime();
            state.urgency=urgency;
            state.threatAngle=(int)Math.toDegrees(Math.atan2(target.getX()-getX(),getZ()-target.getZ()));
            state.activeThreat=weapon.role().independent(age());
            state.incomingIR=weapon.mode==Weapon.Mode.IR?10:0;
        }
        target.systems.incoming=10;
        target.systems.scope.ping(getX()-target.getX(),getZ()-target.getZ(),target.getYRot(),true);

    }
    private void training(ServerLevel world,Jet source,Jet target,int frame){
        if(source==null||source.bot==null||!source.bot.active()){discard();return;}
        Vec3 offset=target.position().add(0,Jet.AXIS,0).subtract(position());
        boolean held=weapon.role().independent(frame)||source.systems.tracking(contact,target.getId());
        if(weapon.mode.lost(held,target.systems.flareTicks>0)||decoy(target)
                ||AirRound.passed(getDeltaMovement().subtract(inherited),offset,frame)){
            entityData.set(AGE,-1);
            coastTicks=1;
            coast(world);
            return;
        }
        warn(target);
        Vec3 step=AirRound.practiceStep(weapon.role(),inherited,getDeltaMovement(),offset,frame);
        Vec3 next=position().add(step);
        if(frame>150||blocked(world,next)){discard();return;}
        Vec3 direction=step.subtract(inherited);
        setRot((float)Math.toDegrees(Math.atan2(-direction.x,direction.z)),
            (float)-Math.toDegrees(Math.atan2(direction.y,direction.horizontalDistance())));
        setDeltaMovement(step);
        boolean hit=target.getBoundingBox().inflate(.25).clip(position(),next).isPresent()
            ||target.getBoundingBox().contains(next);
        setPos(next);
        entityData.set(AGE,frame);
        if(hit){
            target.systems.mission.practiceHit(source);
            if(target.getFirstPassenger() instanceof net.minecraft.server.level.ServerPlayer p)
                Avionics.note(p,"Учебное попадание • "+weapon.label);
            discard();
        }
    }

    private boolean blocked(ServerLevel world,Vec3 next){
        return world.clip(new ClipContext(position(),next,ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,this)).getType()!=HitResult.Type.MISS;
    }

    private void coast(ServerLevel world){
        Vec3 motion=getDeltaMovement();
        Vec3 next=position().add(motion);
        travelled+=motion.length();
        if(coastTicks++>30||travelled>=weapon.airRange()||motion.lengthSqr()<.001
                ||!world.hasChunkAt(BlockPos.containing(next))||blocked(world,next)){
            discard();
            return;
        }
        setOldPosAndRot();
        setPos(next);
        setDeltaMovement(motion.scale(.98).add(0,-.015,0));
    }


    @Override public void tick(){
        super.tick();
        if(!(level() instanceof ServerLevel world)){
            if(trail==null)trail=new LaunchTrail();
            if(!Tactical.replaced(getId()))trail.sample(weapon,age(),position(),getYRot(),getXRot());
            return;
        }
        if(coastTicks>0){coast(world);return;}
        int frame=age()+1;
        if(carrier==null||start==null||getY()<world.getMinBuildHeight()){discard();return;}
        Entity target=null;
        Vec3 next;
        boolean finish=false;
        if(weapon.cruise()){
            if(mark==null||frame>MissileMotion.MAP_TICKS){discard();return;}
            Vec3 end=mark.getCenter();
            next=separation!=null&&frame<separation.length?separation[frame]:
                MissileMotion.map(weapon,start,end,frame);
            finish=frame>=MissileMotion.duration(weapon,start,end);
        }else{
            target=contact==null?null:world.getEntity(contact);
            Jet source=world.getEntity(carrier) instanceof Jet j?j:null;
            if(frame>MissileMotion.AIR_TICKS){discard();return;}
            if(practice){
                if(target instanceof Jet j&&j.isAlive())training(world,source,j,frame);else discard();
                return;
            }
            if(target==null||!target.isAlive()||target instanceof Jet victim&&decoy(victim)||
                    weapon.mode.lost(weapon.role().independent(frame)||source!=null&&source.systems.tracking(contact,target.getId()),
                        target instanceof Jet j&&j.systems.flareTicks>0)||
                    AirRound.passed(getDeltaMovement(),target.getBoundingBox().getCenter().subtract(position()),frame)){
                entityData.set(AGE,-1);
                coastTicks=1;
                if(source!=null&&source.getFirstPassenger() instanceof net.minecraft.server.level.ServerPlayer player)
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("flightblocks.ui.trackLost",weapon.label),true);
                coast(world);
                return;
            }
            if(target instanceof Jet j)warn(j);
            var goal=target.getBoundingBox().getCenter();
            if(frame>AirRole.RELEASE)goal=AmwSupport.aim(position(),getDeltaMovement(),goal,
                target.getDeltaMovement(),weapon.role().pace(frame));
            next=MissileMotion.chase(weapon.role(),position(),getLookAngle(),goal,
                frame,weapon.airRange()-travelled);
        }
        if(!ready(world,next))return;
        var hit=world.clip(new ClipContext(position(),next,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,this));
        if(hit.getType()!=HitResult.Type.MISS){next=hit.getLocation();finish=true;}
        if(target instanceof Jet victim){
            double first=Double.POSITIVE_INFINITY;
            if(distanceToSqr(victim)<1024)
                for(var part:PlaneCollision.partsOf(victim))first=Math.min(first,part.entry(position(),next));
            if(first<=1){
                Vec3 point=position().lerp(next,first);
                Entity owner=pilot==null?null:world.getEntity(pilot);
                var player=owner instanceof net.minecraft.server.level.ServerPlayer p?p:null;
                Entity crew=victim.getFirstPassenger();
                discard();
                if(player!=null&&(victim.isInvulnerableTo(player.damageSources().playerAttack(player))||
                    crew!=null&&(player.isAlliedTo(crew)||crew instanceof net.minecraft.world.entity.player.Player p&&!player.canHarmPlayer(p))))return;
                victim.impact(point,34,player,position().subtract(next),true);
                if(AmwSupport.burst(world,point,4f,getId(),false,true))return;
                AircraftBlast.show(world,point,4f,true);
                world.playSound(null,point.x,point.y,point.z,net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
                    net.minecraft.sounds.SoundSource.HOSTILE,1.4f,1.1f);
                return;
            }
        }else if(target!=null){
            var box=target.getBoundingBox().inflate(.35);
            var impact=box.contains(position())?position():box.clip(position(),next).orElse(null);
            if(impact!=null){
                next=impact;
                finish=true;
                if(target instanceof Missile other){
                    world.broadcastEntityEvent(other,INTERCEPT);
                    other.discard();
                }
            }
        }
        moveFrame(next,frame);
        if(separation!=null&&frame>=separation.length-1)separation=null;
        if(finish){
            discard();
            AircraftBlast.effect(world,this,next,weapon.cruise()?5f:4f,weapon.cruise());
        }else if(!weapon.cruise()&&travelled>=weapon.airRange()-.001)discard();
    }

    // Short, expiring tickets follow the entity, even when nobody watches F5.
    private boolean ready(ServerLevel world,Vec3 next){
        BlockPos at=BlockPos.containing(next);
        if(position().distanceToSqr(next)>32*32||!world.getWorldBorder().isWithinBounds(at)){discard();return false;}
        var cache=world.getChunkSource();
        if(tickCount%3==1){
            cache.addRegionTicket(PATH,chunkPosition(),2,getId());
            var ahead=BlockPos.containing(position().lerp(next,4));
            if(world.getWorldBorder().isWithinBounds(ahead))
                cache.addRegionTicket(PATH,new ChunkPos(ahead),2,getId());
        }
        // Check both intervening chunks when moving across a corner.
        boolean loaded=true;
        for(int x=Math.min(getBlockX(),at.getX())>>4;x<=Math.max(getBlockX(),at.getX())>>4;x++)
            for(int z=Math.min(getBlockZ(),at.getZ())>>4;z<=Math.max(getBlockZ(),at.getZ())>>4;z++){
                if(!world.isPositionEntityTicking(new BlockPos(x<<4,at.getY(),z<<4))){
                    if(tickCount%3==1)cache.addRegionTicket(PATH,new ChunkPos(x,z),2,getId());
                    loaded=false;
                }
            }
        if(loaded){waiting=0;return true;}
        setDeltaMovement(Vec3.ZERO);
        if(++waiting>=200)discard();
        return false;
    }
    private void moveFrame(Vec3 pos,int frame){
        var step=pos.subtract(position());
        travelled+=step.length();
        setDeltaMovement(step);
        if(step.horizontalDistanceSqr()>1.e-9)
            setRot((float)Math.toDegrees(Math.atan2(-step.x,step.z)),(float)Math.toDegrees(Math.atan2(-step.y,step.horizontalDistance())));
        setPos(pos);
        entityData.set(AGE,frame);
    }
    @Override public boolean shouldBeSaved(){return !practice&&super.shouldBeSaved();}
    @Override protected void addAdditionalSaveData(CompoundTag t){
        if(carrier!=null)t.putUUID("FlightBlocksCarrier",carrier);
        if(contact!=null)t.putUUID("FBContact",contact);
        if(pilot!=null)t.putUUID("Pilot",pilot);
        if(mark!=null)t.putLong("Mark",mark.asLong());
        if(start!=null){t.putDouble("X0",start.x);t.putDouble("Y0",start.y);t.putDouble("Z0",start.z);}
        if(separation!=null){
            var points=new net.minecraft.nbt.ListTag();
            for(Vec3 p:separation)points.add(newDoubleList(p.x,p.y,p.z));
            t.put("FBRelease",points);
        }
        t.putDouble("FBTravel",travelled);
        t.putInt("Age",age());
        t.putInt("Coast",coastTicks);
    }
    @Override protected void readAdditionalSaveData(CompoundTag t){
        if(t.hasUUID("FlightBlocksCarrier"))carrier=t.getUUID("FlightBlocksCarrier");
        if(t.hasUUID("FBContact"))contact=t.getUUID("FBContact");
        if(t.hasUUID("Pilot"))pilot=t.getUUID("Pilot");
        if(t.contains("Mark"))mark=BlockPos.of(t.getLong("Mark"));
        if(t.contains("X0"))start=new Vec3(t.getDouble("X0"),t.getDouble("Y0"),t.getDouble("Z0"));
        if(weapon.cruise()&&t.contains("FBRelease")){
            var points=t.getList("FBRelease",9);
            if(points.size()==Math.min(12,MissileMotion.drop(weapon))+1){
                separation=new Vec3[points.size()];
                for(int i=0;i<points.size();i++){
                    var p=points.getList(i);
                    separation[i]=new Vec3(p.getDouble(0),p.getDouble(1),p.getDouble(2));
                }
            }
        }
        travelled=t.getDouble("FBTravel");
        entityData.set(AGE,t.getInt("Age"));
        coastTicks=t.getInt("Coast");
    }
}
