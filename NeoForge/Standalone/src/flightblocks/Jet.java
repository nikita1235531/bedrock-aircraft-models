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
    final Dynamics flight;
    final int variant;
    float roll,oldRoll,gear=1,oldGear=1,hood,oldHood,power,wheel,oldWheel,load=1,x,y;
    boolean down=true,braking;
    private int keys,timeout;
    private double tx,ty,tz;
    private float heading,tilt;
    private int lerp;
    Jet(EntityType<? extends Jet> type,Level level,int variant){
        super(type,level);
        this.variant=variant;
        flight=new Dynamics(variant);
        setNoGravity(true);
    }
    protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(STATE,new Vector3f(0,1,0)).define(MOTION,new Vector3f(0,0,1)).define(STICK,new Vector3f());
    }
    void control(FlightBlocks.Input input){
        x=Mth.clamp(input.x()/127f,-1,1);
        y=Mth.clamp(input.y()/127f,-1,1);
        if((input.buttons()&8)!=0 && (keys&8)==0 && !onGround())down=!down;
        keys=input.buttons();
        timeout=8;
    }
    public void tick(){
        super.tick();
        oldGear=gear; oldRoll=roll; oldHood=hood; oldWheel=wheel;
        if(level().isClientSide){
            if(lerp>0){
                setPos(getX()+(tx-getX())/lerp,getY()+(ty-getY())/lerp,getZ()+(tz-getZ())/lerp);
                setRot(Mth.rotLerp(1f/lerp,getYRot(),heading),Mth.rotLerp(1f/lerp,getXRot(),tilt));
                lerp--;
            }
            var a=entityData.get(STATE);
            roll=Mth.rotLerp(.6f,roll,a.x); gear=a.y; hood=a.z;
            var m=entityData.get(MOTION);
            power=m.x; load=m.z;
            var controls=entityData.get(STICK);
            x=controls.x;y=controls.y;braking=controls.z>0;
            if(gear>.95 && onGround())wheel+=m.y;
            return;
        }
        if(tickCount==1)flight.orient(getYRot(),getXRot(),roll);
        if(!isVehicle()||--timeout<0){
            x=y=0; keys=4;
            power=Math.max(0,power-.055f);
        }
        braking=(keys&4)!=0;
        power=Mth.clamp(power+((keys&1)!=0?.022f:0)-((keys&2)!=0?.035f:0),0,1.1f);
        if(onGround())down=true;
        gear=Mth.approach(gear,down?1:0,.033f);
        hood=Mth.approach(hood,!isVehicle()&&onGround()&&flight.velocity.length()<.1?1:0,.035f);
        flight.step(x,y,power,braking,gear,onGround());
        var v=flight.velocity;
        if(isVehicle() && tickCount%3==0 && v.lengthSquared()>4 && level() instanceof ServerLevel server){
            for(int ahead=3;ahead<=15;ahead+=3){
                var chunk=new ChunkPos(Mth.floor(getX()+v.x*ahead)>>4,Mth.floor(getZ()+v.z*ahead)>>4);
                server.getChunkSource().addRegionTicket(AHEAD,chunk,2,chunk);
            }
        }
        setDeltaMovement(v.x,v.y,v.z);
        move(MoverType.SELF,getDeltaMovement());
        if(horizontalCollision){v.x=v.z=0;power=0;}
        if(verticalCollision)v.y=0;
        setDeltaMovement(v.x,v.y,v.z);
        setRot((float)flight.yaw,(float)flight.pitch);
        roll=(float)flight.roll;
        entityData.set(STATE,new Vector3f(roll,gear,hood));
        entityData.set(MOTION,new Vector3f(power,(float)v.length(),(float)flight.load));
        entityData.set(STICK,new Vector3f(x,y,braking?1:0));
    }
    int speed(){return Math.round(entityData.get(MOTION).y*72);}
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps){
        tx=x;ty=y;tz=z;heading=yaw;tilt=pitch;lerp=2;
    }
    @Override public boolean isPickable(){return true;}
    @Override public boolean canCollideWith(Entity e){return e instanceof Jet;}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<512*512;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(12);}
    @Override protected boolean canAddPassenger(Entity rider){
        return getPassengers().size()<((variant==2||variant==3||variant==4||variant==6)?2:1);
    }
    @Override public InteractionResult interact(Player player,InteractionHand hand){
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
            default->new Vec3(second?.2366:-.2366,3.431,-4.6875);
        };
    }
    static final float AXIS=2.4f;
    static Quaternionf attitude(float yaw,float pitch,float roll){
        return new Quaternionf().rotationYXZ((180-yaw)*Mth.DEG_TO_RAD,-pitch*Mth.DEG_TO_RAD,-roll*Mth.DEG_TO_RAD);
    }
    Quaternionf rotation(float t){
        return attitude(yRotO,xRotO,oldRoll).slerp(attitude(getYRot(),getXRot(),roll),t);
    }
    static Vec3 transform(Vec3 point,Quaternionf rotation){
        var v=rotation.transform(point.add(0,-AXIS,0).toVector3f());
        return new Vec3(v.x,v.y+AXIS,v.z);
    }
    @Override protected void positionRider(Entity passenger,MoveFunction move){
        Vec3 p=position().add(transform(eye(passenger!=getFirstPassenger()),attitude(getYRot(),getXRot(),roll)));
        move.accept(passenger,p.x,p.y-passenger.getEyeHeight(),p.z);
    }
    @Override protected void addAdditionalSaveData(CompoundTag t){
        t.putFloat("Roll",roll);t.putFloat("Power",power);t.putFloat("Gear",gear);t.putBoolean("Down",down);
    }
    @Override protected void readAdditionalSaveData(CompoundTag t){
        roll=t.getFloat("Roll");power=t.getFloat("Power");gear=t.getFloat("Gear");down=t.getBoolean("Down");
        var v=getDeltaMovement();flight.velocity.set(v.x,v.y,v.z);
    }
}