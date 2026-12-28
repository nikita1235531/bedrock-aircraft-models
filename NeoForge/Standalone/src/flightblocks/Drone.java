package flightblocks;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;

final class Drone extends Entity implements DroneLink {
    private static final EntityDataAccessor<Optional<BlockPos>> ANCHOR=SynchedEntityData.defineId(Drone.class,EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Byte> STATE=SynchedEntityData.defineId(Drone.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> PILOT=SynchedEntityData.defineId(Drone.class,EntityDataSerializers.INT);
    final String model;
    private UUID pilot;
    private int keys,remaining,lastInput;
    private boolean armed;
    private Vec3 destination;
    private int steps;
    private float yaw,pitch;
    Drone(EntityType<?> type,Level level,String name){super(type,level);model=name;}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(ANCHOR,Optional.empty()).define(STATE,(byte)0).define(PILOT,-1);
    }
    boolean isKvn(){return model.equals("kvn")||trainingBot();}
    boolean trainingBot(){return model.equals("kvn_training");}
    public BlockPos flightblocks$anchor(){return entityData.get(ANCHOR).orElse(null);}
    public boolean flightblocks$cut(){return entityData.get(STATE)==2;}
    public boolean flightblocks$static(){return entityData.get(STATE)==1;}
    public void flightblocks$wire(BlockPos pos,boolean cut){
        if(!isKvn()||trainingBot())return;
        remaining=0;
        entityData.set(ANCHOR,Optional.of(pos.immutable()));
        entityData.set(STATE,(byte)(cut?2:0));
    }
    public void flightblocks$pulse(){
        if(!isKvn()||DroneLink.optical(this))return;
        remaining=7;
        entityData.set(STATE,(byte)1);
    }
    UUID pilot(){return pilot;}
    boolean running(){return trainingBot()||entityData.get(PILOT)>=0;}
    boolean pilotedBy(Player p){return p!=null && entityData.get(PILOT)==p.getId();}
    private void stop(){
        if(pilot!=null)FleetAudio.play(this,FleetAudio.profile(this)+"_stop",.46f);
        pilot=null;keys=0;armed=false;entityData.set(PILOT,-1);
    }
    boolean open(ServerPlayer p){
        if(trainingBot()||!isAlive()||p.isSpectator()||p.isPassenger()||!PilotMonitor.holds(p,this)
            ||(pilot!=null&&!pilot.equals(p.getUUID()))||distanceToSqr(p)>256*256)return false;
        if(pilot==null)FleetAudio.play(this,FleetAudio.profile(this)+"_start",.54f);
        pilot=p.getUUID();lastInput=tickCount;
        entityData.set(PILOT,p.getId());
        PacketDistributor.sendToPlayer(p,new Fleet.Open(getId()));
        return true;
    }
    void input(ServerPlayer p,Fleet.Control v){
        if(!p.getUUID().equals(pilot))return;
        if(v.keys()<0||!PilotMonitor.holds(p,this)){stop();return;}
        keys=v.keys()&63;
        armed=(v.keys()&1024)!=0&&!model.equals("mavic_3t");
        yaw=Mth.wrapDegrees(v.yaw());pitch=Mth.clamp(v.pitch(),-85,85);lastInput=tickCount;
    }
    record Frame(Vec3 position,Quaternionf rotation){}
    Frame renderFrame(float f){
        return new Frame(getPosition(f),new Quaternionf().rotationYXZ(-getViewYRot(f)*Mth.DEG_TO_RAD,getViewXRot(f)*Mth.DEG_TO_RAD,0));
    }
    Vec3 lens(float f){
        return getPosition(f).add(0,.19,0).add(Vec3.directionFromRotation(getViewXRot(f),getViewYRot(f)).scale(.28));
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int n){
        destination=new Vec3(x,y,z);this.yaw=yaw;this.pitch=pitch;steps=Math.clamp(n,1,3);
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide){
            if(steps>0){
                setPos(position().lerp(destination,1d/steps));
                setRot(Mth.rotLerp(1f/steps,getYRot(),yaw),Mth.lerp(1f/steps,getXRot(),pitch));
                steps--;
            }
            return;
        }
        if(remaining>0 && --remaining==0)entityData.set(STATE,(byte)0);
        if(pilot!=null){
            var p=level().getPlayerByUUID(pilot);
            if(p==null||!p.isAlive()||p.isSpectator()||p.isPassenger()||!PilotMonitor.holds(p,this)
                ||tickCount-lastInput>30||distanceToSqr(p)>256*256)stop();
        }
        Vec3 desired;
        if(pilot!=null){
            setRot(yaw,pitch);
            desired=getLookAngle().scale((keys&1)-((keys>>1)&1))
                .add(Vec3.directionFromRotation(0,yaw+90).scale(((keys>>3)&1)-((keys>>2)&1)))
                .add(0,((keys>>4)&1)-((keys>>5)&1),0);
            if(desired.lengthSqr()>1)desired=desired.normalize();
            desired=desired.scale(isKvn()?.78:.51);
        }else if(trainingBot()){
            setYRot(getYRot()+2);
            desired=getLookAngle().scale(.24).add(0,tickCount<32?.18:.025*Math.sin(tickCount*.06),0);
        }else desired=new Vec3(0,-.18,0);
        Vec3 motion=getDeltaMovement().lerp(desired,.24);
        setDeltaMovement(motion);
        move(MoverType.SELF,motion);
        if(armed&&pilot!=null&&level() instanceof net.minecraft.server.level.ServerLevel world){
            var box=getBoundingBox().inflate(.12);
            var hit=world.getEntities(this,box,e->e.isPickable()&&!pilot.equals(e.getUUID())
                &&!e.isSpectator()&&!e.isAlliedTo(world.getPlayerByUUID(pilot)));
            if(horizontalCollision||verticalCollision||!hit.isEmpty()){
                armed=false;
                AircraftBlast.effect(world,this,position(),2,false);
                discard();return;
            }
        }
        if(horizontalCollision||verticalCollision)setDeltaMovement(Vec3.ZERO);
    }
    @Override public boolean isPickable(){return true;}
    @Override public InteractionResult interact(Player p,InteractionHand h){
        if(!p.isShiftKeyDown()||pilot!=null||!p.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!level().isClientSide){
            var id=DroneLink.optical(this)&&!flightblocks$cut()?"fpv_fiber":model;
            var s=new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(FlightBlocks.id(id)));
            if(!p.getInventory().add(s))p.drop(s,false);
            discard();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource src,float amount){
        if(isInvulnerableTo(src)||amount<=0||level().isClientSide||isRemoved())return false;
        FleetAudio.play(this,"tear",.36f);discard();return true;
    }
    @Override protected void addAdditionalSaveData(CompoundTag t){
        if(flightblocks$anchor()!=null){
            t.putLong("FlightBlocksFiber",flightblocks$anchor().asLong());
            t.putBoolean("FlightBlocksCut",flightblocks$cut());
        }
    }
    @Override protected void readAdditionalSaveData(CompoundTag t){
        if(t.contains("FlightBlocksFiber",4))flightblocks$wire(BlockPos.of(t.getLong("FlightBlocksFiber")),t.getBoolean("FlightBlocksCut"));
    }
}
