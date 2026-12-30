package flightblocks;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.network.syncher.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;
import org.joml.Quaternionf;

public final class Jet extends Entity {
    final Boarding boarding;
    private static final EntityDataAccessor<Float> OUTPUT=SynchedEntityData.defineId(Jet.class,EntityDataSerializers.FLOAT);
    float engineOutput(){return entityData.get(OUTPUT);}
    private static final EntityDataAccessor<Vector3f> STATE=SynchedEntityData.defineId(Jet.class,EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> MOTION=SynchedEntityData.defineId(Jet.class,EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> STICK=SynchedEntityData.defineId(Jet.class,EntityDataSerializers.VECTOR3);
    // Short, non-persistent tickets keep a narrow path ticking as the aircraft crosses chunk borders.
    private static final TicketType<ChunkPos> AHEAD=TicketType.create("flightblocks_flight",
        java.util.Comparator.comparingLong(ChunkPos::toLong),32);
    private static final EntityDataAccessor<Quaternionf> ATTITUDE=SynchedEntityData.defineId(Jet.class,EntityDataSerializers.QUATERNION);
    private static final EntityDataAccessor<Vector3f> VELOCITY=SynchedEntityData.defineId(Jet.class,EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<CompoundTag> SYSTEMS=SynchedEntityData.defineId(Jet.class,EntityDataSerializers.COMPOUND_TAG);
    final Avionics systems;
    final Throttle throttle=new Throttle();
    final Dynamics flight;
    final FlightPlayback playback=new FlightPlayback();
    final int variant;
    float roll,gear=1,oldGear=1,hood,oldHood,power,oldPower,wheel,oldWheel,load=1,x,y;
    boolean down=true,braking;
    private int arrestTicks;
    float dragChute,oldDragChute;
    private void arrest(){
        if(variant!=5)return;
        var v=flight.velocity;
        if(!onGround()||gear<.95f||power>.45f){arrestTicks=0;return;}
        if(arrestTicks==0&&v.length()>.55){
            Vec3 hook=position().add(transform(new Vec3(0,.08,9.72),attitude(getYRot(),0,0)));
            int samples=(int)Math.ceil(v.length()*2);
            for(int i=0;i<=samples;i++){
                var point=net.minecraft.core.BlockPos.containing(hook.add(v.x*i/samples,0,v.z*i/samples));
                if(level().getBlockState(point).is(net.minecraft.world.level.block.Blocks.TRIPWIRE)){
                    arrestTicks=24;
                    if(getFirstPassenger() instanceof net.minecraft.server.level.ServerPlayer p)Avionics.note(p,"Гак • трос захвачен");
                    break;
                }
            }
        }
        if(arrestTicks>0){
            arrestTicks--;
            v.x*=.82;v.z*=.82;
        }
    }
    private int keys,timeout;
    boolean starting(){return (keys&1)!=0;}
    TrainingBot bot;
    private boolean landingRoll;
    long handled;
    private double runwayHeight;
    private int runwayTick=-100;

    double gearSupportHeight(Vec3 movement,boolean landing){
        if(landing)return getY();
        // Keep the last runway plane while the wheels clear it during rotation.
        return LandingGear.leaving(gear,movement.y,tickCount-runwayTick,getY()-runwayHeight)?runwayHeight:Double.NEGATIVE_INFINITY;
    }

    Jet(EntityType<? extends Jet> type,Level level,int variant){
        super(type,level);
        this.variant=variant;
        boarding=new Boarding(this);
        flight=new Dynamics(variant);systems=new Avionics(this);
        setNoGravity(true);
    }
    protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(SYSTEMS,new CompoundTag());
        b.define(ATTITUDE,attitude(0,0,0)).define(VELOCITY,new Vector3f());
        b.define(OUTPUT,0f);
        b.define(STATE,new Vector3f(1,0,0)).define(MOTION,new Vector3f(0,0,1)).define(STICK,new Vector3f());
    }
    void control(FlightBlocks.Input input){
        x=Mth.clamp(input.x()/127f,-1,1);
        y=Mth.clamp(input.y()/127f,-1,1);
        keys=input.buttons() & 31;
        timeout=8;
    }
    private final ImpactHistory history=new ImpactHistory();
    public void tick(){
        super.tick();
        if(!level().isClientSide)history.sample(this);
        systems.tick();
        if(isRemoved())return;
        oldDragChute=dragChute;
        oldGear=gear; oldPower=power; oldHood=hood; oldWheel=wheel;
        if(level().isClientSide){
            var synced=entityData.get(SYSTEMS);
            systems.read(synced,false);
            var pos=playback.position(getX(),getY(),getZ(),entityData.get(VELOCITY));
            setPos(pos.x,pos.y,pos.z);
            var state=entityData.get(STATE);
            gear=state.x; hood=state.y; power=state.z;
            var motion=entityData.get(MOTION);
            // MOTION.x carries the visual roll command. Velocity already travels in VELOCITY.
            playback.aileronStep(motion.x);
            load=motion.z;
            playback.update(entityData.get(ATTITUDE),entityData.get(STICK),motion.y*72);
            // Read angles back only for instruments. The model and camera share the quaternion.
            var angles=playback.rotation(1).getEulerAnglesYXZ(new Vector3f());
            setRot(Mth.wrapDegrees(180-angles.y*Mth.RAD_TO_DEG),-angles.x*Mth.RAD_TO_DEG);
            roll=-angles.z*Mth.RAD_TO_DEG;
            if(gear>.95 && Chassis.supported(this)){
                var velocity=entityData.get(VELOCITY);
                var forward=Vec3.directionFromRotation(0,getYRot());
                wheel+=(float)(velocity.x*forward.x+velocity.z*forward.z);
            }
            return;
        }
        if(bot!=null){
            if(!bot.fly(this))return;
        }else {pilotStep();arrest();}
        var v=flight.velocity;
        dragChute=Mth.approach(dragChute,Handling.chute(variant,onGround(),braking,power,v.length())?1f:0f,.1f);
        if(onGround()&&dragChute>0&&power<.22){
            double drag=1-.055*dragChute;
            v.x*=drag;v.z*=drag;
        }
        boolean training=bot!=null&&bot.freeTraining();
        if((training||isVehicle()&&v.lengthSquared()>4) && (tickCount+getId())%3==0 && level() instanceof ServerLevel server){
            long previous=Long.MIN_VALUE;
            for(int ahead=training?0:3;ahead<=(training?6:15);ahead+=3){
                var chunk=new ChunkPos(Mth.floor(getX()+v.x*ahead)>>4,Mth.floor(getZ()+v.z*ahead)>>4);
                if(chunk.toLong()==previous)continue;
                previous=chunk.toLong();
                server.getChunkSource().addRegionTicket(AHEAD,chunk,2,chunk);
            }
        }
        brakeTravel=Airbrake.step(brakeTravel,braking?1:0);
        boolean wasOnGround=onGround();
        if(landingRoll){
            // Keep the wheels on the runway until the pilot commands another takeoff.
            boolean takeoff=power>=.65f&&y<-.1f;
            if(!wasOnGround||v.x*v.x+v.z*v.z<.85*.85||takeoff)landingRoll=false;
            else v.y=Math.min(v.y,-.01);
        }
        if(wasOnGround&&gear>=.95){
            runwayHeight=getY();
            runwayTick=tickCount;
        }
        var motion=new Vec3(v.x,v.y,v.z);
        if(strikeBlocks(motion))return;
        var path=getBoundingBox().expandTowards(motion);
        var destination=position().add(motion);
        boolean landing=gear>=.95&&v.y<=0&&!Dynamics.groundCrash(onGround(),true,v.y,gear,flight.pitch,flight.roll);
        setDeltaMovement(motion);
        move(MoverType.SELF,motion);
        // Keep vanilla wheel support, entity contacts and world borders. Empty corners
        // of the network tracking box must not arrest flight or trigger a crash.
        if((horizontalCollision||verticalCollision&&!landing&&v.y>=0)&&level().getWorldBorder().isWithinBounds(path)
                &&level().getEntityCollisions(this,path).isEmpty()){
            setPos(destination.x,landing||v.y<0?getY():destination.y,destination.z);
            horizontalCollision=false;
            if(!landing&&v.y>=0){
                verticalCollision=verticalCollisionBelow=false;
                setOnGround(false);
            }
        }
        if(!wasOnGround&&onGround()&&landing&&v.y<0)
            landingRoll=true;
        if(bot!=null&&(horizontalCollision||verticalCollision)){discard();return;}
        if(horizontalCollision){v.x=v.z=0;power=0;}
        if(verticalCollision)v.y=0;
        setDeltaMovement(v.x,v.y,v.z);
        setRot((float)flight.yaw,(float)flight.pitch);
        roll=(float)flight.roll;
        if(tickCount%2==0)syncSystems();
        entityData.set(ATTITUDE,attitude(getYRot(),getXRot(),roll));
        entityData.set(VELOCITY,new Vector3f((float)v.x,(float)v.y,(float)v.z));
        entityData.set(OUTPUT,(float)flight.engine.output());
        entityData.set(STATE,new Vector3f(gear,hood,power));
        entityData.set(MOTION,new Vector3f(bot==null?flight.aileron():roll/60f,(float)v.length(),(float)flight.load));
        entityData.set(STICK,new Vector3f(flight.aileron(),flight.elevator(),braking?1:0));
    }
    private double wingClearance(){
        if(onGround()||Math.abs(roll)>=40||Math.abs(getXRot())>=30)return Double.POSITIVE_INFINITY;
        var wing=WingDamage.layout(variant);
        var from=position().add(0,wing.height-LandingGear.settle(variant,gear),0);
        var hit=level().clip(new ClipContext(from,from.add(0,-wing.span,0),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,this));
        return from.distanceTo(hit.getLocation())/wing.span;
    }

    private void pilotStep(){
        if(tickCount==1)flight.orient(getYRot(),getXRot(),roll);
        if(!isVehicle()||--timeout<0){
            x=y=0; keys=4;
            power=Math.max(0,power-.055f);
        }
        if(systems.blackout()){x=y=0;keys=0;}
        braking=(keys&4)!=0||((keys&2)!=0&&power<=.02);
        power=throttle.update(power,(keys&1)!=0,(keys&2)!=0,(keys&16)!=0,getFirstPassenger()==null?-1:getFirstPassenger().getId());
        power=Math.min(power,systems.engines.powerLimit());
        if(systems.hot())power=Math.min(power,1);
        if(systems.fuel<=0)power=0;
        if(systems.hull<35)power=Math.min(power,.72f);
        if(onGround())down=true;
        gear=Mth.approach(gear,down?1:0,.022f*systems.faults.pressure());
        boarding.tick();
        float bank=AirframeHealth.authority(systems.modules,x);
        bank*=systems.faults.pressure()*WingDamage.control(systems.wings,bank<0?0:1);
        flight.payload(systems.slots,systems.racks);
        flight.clearance=wingClearance();
        var wing=WingDamage.layout(variant);
        flight.height=flight.clearance*wing.span-wing.height+LandingGear.settle(variant,gear);
        flight.altitude(getY());
        double limit=systems.fuel<=0?0:systems.engines.powerLimit();
        if(flight.engine.output()>limit)flight.engine.restore(limit);
        flight.damage(systems.engines.imbalance((float)flight.engine.output()),systems.damage.yawScale(variant));
        flight.fuel=systems.fuel*.01;
        flight.step(Mth.clamp(bank+WingDamage.pull(systems.wings),-1f,1f),y*systems.faults.elevator()*(.5f+.005f*systems.health(2))*systems.damage.pitchScale(),power,braking,gear,onGround());
    }
    /** A manned aircraft counts like its pilot: both sides keep it over chunks that are not ready, otherwise the pilot falls out of the seat. */
    @Override public boolean isAlwaysTicking(){return getFirstPassenger() instanceof net.minecraft.world.entity.player.Player;}
    @Override public boolean shouldBeSaved(){return bot==null&&super.shouldBeSaved();}
    void syncSystems(){
        var tag=systems.save();
        entityData.set(SYSTEMS,tag);
    }
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource damage,float value){
        if(level().isClientSide||isRemoved()||value<=0||isInvulnerableTo(damage))return false;
        var direct=damage.getDirectEntity();
        Vec3 point=damage.getSourcePosition();
        Vec3 path=null;
        if(direct instanceof net.minecraft.world.entity.projectile.Projectile projectile){
            point=projectile.position();
            path=projectile.getDeltaMovement().scale(-1);
        }
        var attacker=damage.getEntity();
        if(direct!=null&&Missile.tracked(direct)&&direct.getPersistentData().hasUUID("FlightBlocksPilot"))
            attacker=level().getPlayerByUUID(direct.getPersistentData().getUUID("FlightBlocksPilot"));
        if(attacker instanceof Jet carrier)attacker=carrier.getFirstPassenger();
        impact(point,value,attacker instanceof net.minecraft.server.level.ServerPlayer player?player:null,path);
        return true;
    }
    Vec3 wingPoint(int side,double r){
        var layout=WingDamage.layout(variant);
        double sweep=layout==WingDamage.FENCER?.49*FlightProfile.fencerSweep(speed()):0;
        double z=switch(layout){
            case FALCON->.4*r+.52;
            case RAPTOR->.44*r+.95;
            case DELTA->.51*r+.89;
            case MIG->.55*r+.55;
            case FLANKER->.52*r+1.8;
            case FENCER->.15*r+2.54;
        };
        z+=(r-layout.root)*(Math.sin(sweep)+.46*(Math.cos(sweep)-1));
        r=layout.root+(r-layout.root)*(Math.cos(sweep)-.46*Math.sin(sweep));
        return new Vec3(side==0?-r:r,layout.height,z);
    }
    float brakeTravel;
    private boolean strikeBlocks(Vec3 motion){
        var pose=attitude(getYRot(),getXRot(),roll);
        motion=onWheels(motion);
        for(var hit:BlockStrike.contacts(this,motion,brakeTravel)){
            Vec3 at=position().add(motion.scale(hit.time()));
            int zone=hit.zone();
            if(zone<0){
                if(hit.hull()&&scrapes(hit.point(),motion))continue;
                setPos(at);
                damageHull(systems.hull,hit.point());
                return true;
            }
            int side=zone/3;
            if(WingDamage.missing(systems.wings,side)||zone%3==2&&WingDamage.broken(systems.wings,side))continue;
            var point=pose.transformInverse(hit.point().subtract(at).add(0,-AXIS,0).toVector3f());
            int fault=systems.faults.strike(zone,-1,point.x,point.y,point.z,40);
            history.mark(this,point,zone,-1,fault,null,null);
            strikeWing(zone,40,hit.point());
            syncSystems();
        }
        return false;
    }
    /** The wheels stop at the runway, so nothing above them sinks any deeper in this tick. */
    private Vec3 onWheels(Vec3 motion){
        if(gear<.95||motion.y>=0)return motion;
        var from=position().add(motion.x,.05,motion.z);
        var hit=level().clip(new ClipContext(from,from.add(0,motion.y-.05,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
        if(hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS)return motion;
        return new Vec3(motion.x,Math.min(0,hit.getLocation().y-getY()),motion.z);
    }
    private int scraped=-100;
    /** The tail brushes the runway with the wheels down: sparks and a scratch, not a crash. */
    private boolean scrapes(Vec3 point,Vec3 motion){
        var back=point.subtract(position());
        double behind=-(back.x*flight.velocity.x+back.z*flight.velocity.z)/Math.max(.01,Math.hypot(flight.velocity.x,flight.velocity.z));
        if(gear<.95||motion.y<-.3||flight.velocity.y<-.35||behind<2.5||Math.abs(roll)>12||back.y>.25)return false;
        // The strip pushes the nose down again.
        flight.lowerNose(.6);
        if(tickCount-scraped>20){
            scraped=tickCount;
            damageHull(Math.min(4,Math.max(0,systems.hull-1)));
        }
        return true;
    }
    private void strikeWing(int zone,float value,Vec3 contact){
        int side=zone/3;
        long before=systems.wings;
        systems.wings=WingDamage.impact(before,zone,value);
        boolean gone=WingDamage.missing(systems.wings,side)&&!WingDamage.missing(before,side);
        if(!gone&&(!WingDamage.broken(systems.wings,side)||WingDamage.broken(before,side)))return;
        systems.loseStores();
        detach((gone?0:2)+side,contact);
    }
    /** Fire weakens the spar from the root outwards until the wing drops. */
    void scorchWing(int side,int points){
        long before=systems.wings;
        if(WingDamage.missing(before,side)){systems.blaze.fire[side]=0;return;}
        systems.wings=WingDamage.hit(WingDamage.hit(before,side*3,points),side*3+1,points);
        if(WingDamage.missing(systems.wings,side)){
            systems.loseStores();
            systems.blaze.fire[side]=systems.blaze.leak[side]=0;
            detach(side,position().add(Jet.transform(wingPoint(side,WingDamage.layout(variant).root),attitude(getYRot(),getXRot(),roll))));
        }
    }
    private void detach(int piece,Vec3 contact){
        if(level() instanceof ServerLevel server){
            server.broadcastEntityEvent(this,(byte)(90+piece));
            var chips=new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState());
            server.sendParticles(chips,contact.x,contact.y,contact.z,piece<2?46:20,.7,.25,.7,.28);
            playSound(net.minecraft.sounds.SoundEvents.ANVIL_BREAK,1.3f,.77f);
        }
    }
    void impact(Vec3 hit,float value,net.minecraft.server.level.ServerPlayer pilot,Vec3 path){
        impact(hit,value,pilot,path,false);
    }
    void impact(Vec3 hit,float value,net.minecraft.server.level.ServerPlayer pilot,Vec3 path,boolean missileHit){
        if(level().isClientSide||isRemoved()||value<=0||!Float.isFinite(value))return;
        float missileLoss=missileHit?value:0;
        if(hit!=null){
            var local=attitude(getYRot(),getXRot(),roll).transformInverse(hit.subtract(position()).add(0,-AXIS,0).toVector3f());
            float sweep=(float)FlightProfile.fencerSweep(speed());
            int zone=WingDamage.layout(variant).zone(-local.x,local.y+AXIS,-local.z,sweep,systems.fold);
            if(zone<0&&sweep<.02f&&systems.fold<.02f)zone=AirframeDamage.wing(variant,local.x,local.y+AXIS,local.z);
            int tail=zone<0?AirframeDamage.section(variant,local.x,local.y+AXIS,local.z):-1;
            int fault=systems.faults.strike(zone,tail,local.x,local.y,local.z,value);
            history.mark(this,local,zone,tail,fault,pilot,path);
            float mx=local.x,my=local.y+AXIS,mz=local.z;
            // Store marks in the undeformed mesh so decals follow sweep and fold.
            WingDamage plan=WingDamage.layout(variant);
            if(zone>=0&&plan==WingDamage.FENCER){
                double a=.49*sweep;
                double offset=(Math.abs(mx)-plan.root)/(Math.cos(a)-.46*Math.sin(a));
                mx=(float)Math.copySign(plan.root+offset,mx);
                mz-=offset*(Math.sin(a)+.46*(Math.cos(a)-1));
            }else if(zone>=0&&variant==5&&systems.fold>0){
                double a=systems.fold*Math.PI/2;
                double dx=Math.abs(mx)-WingDamage.FOLD,dy=my-plan.height;
                if(dx*Math.cos(a)+dy*Math.sin(a)>0){
                    mx=(float)Math.copySign(WingDamage.FOLD+dx*Math.cos(a)+dy*Math.sin(a),mx);
                    my=(float)(plan.height+dy*Math.cos(a)-dx*Math.sin(a));
                }
            }
            systems.damage.mark(mx,my,mz,value);
            // The wings hold fuel up to the break, the body between the cockpit and the engines.
            if(zone>=0&&zone%3<2&&!WingDamage.missing(systems.wings,zone/3))systems.blaze.hit(zone/3,value,systems.fuel>0,random::nextDouble);
            else if(zone<0&&tail<0&&local.z>-3&&local.z<4)systems.blaze.hit(Blaze.BODY,value,systems.fuel>0,random::nextDouble);
            if(zone>=0){
                strikeWing(zone,value,hit);
                value=Math.min(28,value*.45f);
            }else{
                if(tail>=0){
                    if(systems.damage.hit(tail,value))detach(4+tail,hit);
                    value=Math.min(22,value*.55f);
                }else{
                    if(local.z>2&&local.z<11&&Math.abs(local.x)<2.6)
                        systems.engines.hit(local.x>0?1:0,value,systems.fuel>0);
                }
            }
            if(value>0&&pilot!=null&&pilot.getVehicle() instanceof Jet attacker&&attacker!=this&&attacker.systems.lastShot>=0&&missileHit){
                var info=attacker.systems;
                info.review=60;info.reviewType=variant;
                info.reviewPart=zone>=0?1+zone/3:tail>=0?3:local.z>2&&local.z<11&&Math.abs(local.x)<2.6?4:0;
                info.reviewWings=systems.wings;info.reviewTail=systems.damage.lost();
                info.reviewFire=systems.fire();
                attacker.syncSystems();
            }
            int part=AirframeHealth.section(local.x,-local.z);
            systems.modules=AirframeHealth.hit(systems.modules,part,Math.round(value*1.6f));
        }
        systems.hitFlash=12;
        // Wing and tail caps limit local gun damage, not the missile blast.
        damageHull(Math.max(value,missileLoss));
    }
    void damageHull(float value){damageHull(value,null);}
    private void damageHull(float value,Vec3 groundHit){
        boolean crash=groundHit!=null;
        if(isRemoved())return;
        systems.hull=Math.max(0,systems.hull-value);
        syncSystems();
        if(systems.hull==0 && level() instanceof ServerLevel world){
            if(bot!=null)bot.destroyed(this);
            history.finish(this,world);
            int breakup=crash?GROUND_BREAKUP:90;
            for(int side=0;side<2;side++)if(!WingDamage.missing(systems.wings,side))
                world.broadcastEntityEvent(this,(byte)(breakup+side));
            for(int part=0;part<4;part++)if(!systems.damage.gone(part))
                world.broadcastEntityEvent(this,(byte)(breakup+4+part));
            world.broadcastEntityEvent(this,crash?(byte)(GROUND_BREAKUP+Breakup.FUSELAGE):AIR_WRECK);
            boolean explodes=bot==null||crash;
            var crew=getPassengers();
            if(explodes)world.broadcastEntityEvent(this,CRASH_SOUND);
            boarding.emergency=true;
            ejectPassengers();
            // Remove first so the same blast cannot destroy the jet recursively.
            discard();
            if(explodes){
                var blast=world.damageSources().explosion(this,null);
                for(var passenger:crew)
                    if(passenger instanceof Player player&&!player.isCreative()&&!player.isSpectator())
                        player.hurt(blast,Math.max(200f,player.getMaxHealth()*20f));
                AircraftBlast.detonate(world,this,groundHit);
            }
        }
    }
    static final byte AIR_WRECK=88, FLARE_BURST=89, GUN_SOUND=98, CRASH_SOUND=99;
    int lastFlare=-100;
    private static final int GROUND_BREAKUP=100;
    @Override public void handleEntityEvent(byte event){
        if(level().isClientSide&&event==AIR_WRECK){Breakup.spawn(this,Breakup.FUSELAGE,false);return;}
        if(level().isClientSide&&event==FLARE_BURST){
            lastFlare=tickCount;
            FlareDisplay.add(this);
            return;
        }
        if(level().isClientSide&&event==GUN_SOUND){
            Atmosphere.cannon(this);
            CombatParticles.muzzle(this);
            return;
        }
        if(level().isClientSide&&event==CRASH_SOUND){Atmosphere.crash(this);return;}
        if(event>=GROUND_BREAKUP&&event<=GROUND_BREAKUP+Breakup.FUSELAGE&&level().isClientSide)
            Breakup.spawn(this,event-GROUND_BREAKUP,true);
        else if(event>=90&&event<98&&level().isClientSide)Breakup.spawn(this,event-90,false);
        else super.handleEntityEvent(event);
    }
    Vec3 flightVelocity(){
        Vector3f v=entityData.get(VELOCITY);
        return new Vec3(v.x,v.y,v.z);
    }
    int speed(){return Math.round(entityData.get(MOTION).y*72);}
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps){
        playback.receive(x,y,z);
    }
    @Override public boolean isPickable(){return true;}
    @Override public boolean canCollideWith(Entity e){return e instanceof Jet;}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<512*512;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(12);}
    static int seats(int variant){return variant==2||variant==3||variant==4||variant==6?2:1;}
    @Override protected boolean canAddPassenger(Entity rider){
        return bot==null&&getPassengers().size()<seats(variant);
    }
    @Override public InteractionResult interact(Player player,InteractionHand hand){
        if(bot!=null)return InteractionResult.PASS;
        if(player.isShiftKeyDown())return InteractionResult.sidedSuccess(level().isClientSide);
        if(player instanceof net.minecraft.server.level.ServerPlayer p)boarding.use(p);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity rider){
        if(boarding.ready()){
            Vec3 foot=boarding.rung(0,0);
            if(level().noCollision(rider,rider.getBoundingBox().move(foot.subtract(rider.position()))))return foot;
        }
        return super.getDismountLocationForPassenger(rider);
    }
    Vec3 eye(boolean second){
        return switch(variant){
            case 0,1->new Vec3(0,2.94,-4.04);
            case 2,3->new Vec3(second?.40:-.40,3.469,-5.94);
            case 4->second?new Vec3(0,3.788,-3.44):new Vec3(0,3.65,-4.85);
            case FlightBlocks.F22->new Vec3(0,2.981,-5.65);
            case FlightBlocks.F16C->new Vec3(0,2.70,-3.72);
            case 7->new Vec3(0,2.90,-3.75);
            case 5->new Vec3(0,3.638,-4.78);
            default->new Vec3(second?.3875:-.3875,3.438,-4.72);
        };
    }
    static final float AXIS=2.4f;
    static Quaternionf attitude(float yaw,float pitch,float roll){
        return new Quaternionf().rotationYXZ((180-yaw)*Mth.DEG_TO_RAD,-pitch*Mth.DEG_TO_RAD,-roll*Mth.DEG_TO_RAD);
    }
    Quaternionf rotation(float t){
        return playback.rotation(t);
    }
    static Vec3 transform(Vec3 point,Quaternionf rotation){
        var v=rotation.transform(point.add(0,-AXIS,0).toVector3f());
        return new Vec3(v.x,v.y+AXIS,v.z);
    }
    @Override protected void positionRider(Entity passenger,MoveFunction move){
        Vec3 p=position().add(transform(eye(passenger!=getFirstPassenger()),level().isClientSide?rotation(1):attitude(getYRot(),getXRot(),roll)));
        move.accept(passenger,p.x,p.y-passenger.getEyeHeight(),p.z);
    }
    @Override protected void addAdditionalSaveData(CompoundTag t){
        t.put("avionics",systems.save());
        t.putFloat("EngineOutput",(float)flight.engine.output());
        t.putFloat("Roll",roll);t.putFloat("Power",power);t.putFloat("Gear",gear);t.putBoolean("Down",down);
    }
    @Override protected void readAdditionalSaveData(CompoundTag t){
        systems.read(t.getCompound("avionics"),true);
        roll=t.getFloat("Roll");power=t.getFloat("Power");gear=t.getFloat("Gear");down=t.getBoolean("Down");
        flight.engine.restore(t.contains("EngineOutput")?t.getFloat("EngineOutput"):power);
        var v=getDeltaMovement();flight.velocity.set(v.x,v.y,v.z);
    }
}