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
import net.minecraft.world.phys.*;
import org.joml.Vector3f;
import org.joml.Quaternionf;

public final class Jet extends Entity {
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
    private int keys,timeout;
    TrainingBot bot;
    private boolean manualRoll;

    Jet(EntityType<? extends Jet> type,Level level,int variant){
        super(type,level);
        this.variant=variant;
        flight=new Dynamics(variant);systems=new Avionics(this);
        setNoGravity(true);
    }
    protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(SYSTEMS,new CompoundTag());
        b.define(ATTITUDE,attitude(0,0,0)).define(VELOCITY,new Vector3f());
        b.define(STATE,new Vector3f(1,0,0)).define(MOTION,new Vector3f(0,0,1)).define(STICK,new Vector3f());
    }
    void control(FlightBlocks.Input input){
        x=Mth.clamp(input.x()/127f,-1,1);
        y=Mth.clamp(input.y()/127f,-1,1);
        if((input.buttons()&8)!=0 && (keys&8)==0 && !onGround())down=!down;
        keys=input.buttons() & 31;
        manualRoll=(input.buttons()&32)!=0;
        timeout=8;
    }
    public void tick(){
        super.tick();systems.tick();
        if(isRemoved())return;
        oldGear=gear; oldPower=power; oldHood=hood; oldWheel=wheel;
        if(level().isClientSide){
            systems.read(entityData.get(SYSTEMS),false);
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
            if(gear>.95 && onGround())wheel+=motion.y;
            return;
        }
        if(bot!=null){
            if(!bot.fly(this))return;
        }else pilotStep();
        var v=flight.velocity;
        if(isVehicle() && tickCount%3==0 && v.lengthSquared()>4 && level() instanceof ServerLevel server){
            for(int ahead=3;ahead<=15;ahead+=3){
                var chunk=new ChunkPos(Mth.floor(getX()+v.x*ahead)>>4,Mth.floor(getZ()+v.z*ahead)>>4);
                server.getChunkSource().addRegionTicket(AHEAD,chunk,2,chunk);
            }
        }
        setDeltaMovement(v.x,v.y,v.z);
        move(MoverType.SELF,getDeltaMovement());
        if(bot!=null&&(horizontalCollision||verticalCollision)){discard();return;}
        if(horizontalCollision&&v.length()>1.5)hurt(damageSources().flyIntoWall(),(float)v.length()*6);
        if(verticalCollision&&v.y<-.65)hurt(damageSources().fall(),(float)-v.y*12);
        if(horizontalCollision){v.x=v.z=0;power=0;}
        if(verticalCollision)v.y=0;
        setDeltaMovement(v.x,v.y,v.z);
        setRot((float)flight.yaw,(float)flight.pitch);
        roll=(float)flight.roll;
        if(tickCount%2==0)syncSystems();
        entityData.set(ATTITUDE,attitude(getYRot(),getXRot(),roll));
        entityData.set(VELOCITY,new Vector3f((float)v.x,(float)v.y,(float)v.z));
        entityData.set(STATE,new Vector3f(gear,hood,power));
        entityData.set(MOTION,new Vector3f(bot==null?flight.aileron():roll/60f,(float)v.length(),(float)flight.load));
        entityData.set(STICK,new Vector3f(flight.aileron(),flight.elevator(),braking?1:0));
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
        gear=Mth.approach(gear,down?1:0,.033f);
        hood=Mth.approach(hood,!isVehicle()&&onGround()&&flight.velocity.length()<.1?1:0,.035f);
        float steering=manualRoll||onGround()?x:flight.mouseBank(x);
        float bank=AirframeHealth.authority(systems.modules,steering);
        bank*=WingDamage.control(systems.wings,bank<0?0:1);
        flight.step(Mth.clamp(bank+WingDamage.pull(systems.wings),-1f,1f),y*(.5f+.005f*systems.health(2)),power,braking,gear,onGround());
    }
    @Override public boolean shouldBeSaved(){return bot==null&&super.shouldBeSaved();}
    void syncSystems(){entityData.set(SYSTEMS,systems.save());}
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource damage,float value){
        if(level().isClientSide||isRemoved()||value<=0||isInvulnerableTo(damage))return false;
        Vec3 hit=damage.getSourcePosition();
        if(hit!=null){
            var local=attitude(getYRot(),getXRot(),roll).transformInverse(hit.subtract(position()).add(0,-AXIS,0).toVector3f());
            float sweep=(float)Math.clamp((speed()-230)/190.,0.,1.);
            int zone=WingDamage.layout(variant).zone(-local.x,local.y+AXIS,-local.z,sweep,systems.fold);
            systems.wings=WingDamage.hit(systems.wings,zone,Math.round(value*1.6f));
            systems.loseStores();
            if(local.z>2&&Math.abs(local.x)<2.6)
                systems.engines.hit(local.x>0?1:0,value,systems.fuel>0);
            int part=AirframeHealth.section(local.x,-local.z);
            systems.modules=AirframeHealth.hit(systems.modules,part,Math.round(value*1.6f));
        }
        systems.hitFlash=12;
        damageHull(value);
        return true;
    }
    void damageHull(float value){
        systems.hull=Math.max(0,systems.hull-value);
        syncSystems();
        if(systems.hull==0 && level() instanceof ServerLevel world){
            // Remove first so the same blast cannot destroy the jet recursively.
            ejectPassengers();
            discard();
            if(bot==null)AircraftBlast.detonate(world,this);
        }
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
    @Override protected boolean canAddPassenger(Entity rider){
        return bot==null&&getPassengers().size()<((variant==2||variant==3||variant==4||variant==6)?2:1);
    }
    @Override public InteractionResult interact(Player player,InteractionHand hand){
        if(bot!=null)return InteractionResult.PASS;
        if(player.isShiftKeyDown()&&player.isCreative()&&!isVehicle()){
            if(!level().isClientSide)discard();
        }else if(!level().isClientSide&&!player.startRiding(this))return InteractionResult.PASS;
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    Vec3 eye(boolean second){
        return switch(variant){
            case 0,1->new Vec3(0,3.478,-4.418);
            case 2,3->new Vec3(second?.338:-.338,3.572,-5.54);
            case 4->second?new Vec3(0,4.035,-3.06):new Vec3(0,3.91,-4.935);
            case 5->new Vec3(0,3.91,-4.935);
            default->new Vec3(second?.20:-.20,3.47,-4.62);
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
        t.putFloat("Roll",roll);t.putFloat("Power",power);t.putFloat("Gear",gear);t.putBoolean("Down",down);
    }
    @Override protected void readAdditionalSaveData(CompoundTag t){
        systems.read(t.getCompound("avionics"),true);
        roll=t.getFloat("Roll");power=t.getFloat("Power");gear=t.getFloat("Gear");down=t.getBoolean("Down");
        var v=getDeltaMovement();flight.velocity.set(v.x,v.y,v.z);
    }
}