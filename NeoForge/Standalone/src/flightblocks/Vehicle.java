package flightblocks;

import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Block-scale arcade vehicles. Deployment, crew, ammunition and damage are server-owned. */
final class Vehicle extends Entity {
    private static final EntityDataAccessor<Integer> FLAGS=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HP=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AMMO=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFT=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> FRIENDS=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.COMPOUND_TAG);
    // Session-local reference, never persisted in a vehicle item or save.
    private static final EntityDataAccessor<Integer> LAST_ROUND=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    int lastRound(){return entityData.get(LAST_ROUND);}
    void launched(int id){entityData.set(LAST_ROUND,id);}
    final String model;
    private int cooldown,input,last,timeout;
    private UUID owner;
    private Vec3 end;
    private float yaw,pitch;
    private int steps;
    double travel,previousTravel,turn,previousTurn;
    float wheelAngle(Chassis.Wheel w,float t){
        return Chassis.angle(w,Mth.lerp(t,previousTravel,travel),Mth.lerp(t,previousTurn,turn),Chassis.scale(model));
    }
    private boolean running,moving,radarAudible;
    private int soundDelay;
    Vehicle(EntityType<?> type,Level level,String name){
        super(type,level);model=name;entityData.set(AMMO,slots());
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(FRIENDS,new CompoundTag()).define(FLAGS,0).define(HP,100).define(AMMO,0).define(TARGET,-1).define(LIFT,0);
        b.define(LAST_ROUND,-1);
    }
    boolean iskander(){return model.startsWith("iskander_");}
    boolean buk(){return model.startsWith("buk");}
    boolean rotor(){return model.equals("helicopter");}
    boolean radar(){return model.equals("buk_radar");}
    int slots(){return radar()?0:buk()?4:rotor()?6:model.startsWith("iskander")?2:8;}
    int rounds(){return entityData.get(AMMO);}
    int health(){return entityData.get(HP);}
    int lift(){return entityData.get(LIFT);}
    int target(){return entityData.get(TARGET);}
    boolean healthy(){return health()>20;}
    boolean auto(){return radar()?(entityData.get(FLAGS)&64)==0:(entityData.get(FLAGS)&4)!=0;}
    boolean assisted(){return (entityData.get(FLAGS)&16)!=0;}
    int fireMode(){return auto()?2:assisted()?1:0;}
    boolean waiting(){return (entityData.get(FLAGS)&32)!=0;}
    private void setFireMode(int mode){
        int bits=entityData.get(FLAGS)&~(4|16|64);
        if(radar()&&mode==0)bits|=64;
        entityData.set(FLAGS,bits|(mode==2?4:mode==1?16:0));
        if(linked())flag(8);
        if(mode!=0)select(false);
    }
    void consoleAction(int action,int expected){
        if(!buk()||!armed())return;
        if(action>=0&&action<=2){
            if(!radar()||action!=1)setFireMode(action);
        }else if(action==3&&!radar()&&!auto()&&expected>=0&&target()==expected)fire();
    }
    boolean deploying(){return (entityData.get(FLAGS)&1)!=0;}
    boolean armed(){return healthy()&&lift()==40&&(entityData.get(FLAGS)&2)!=0;}
    String deploy(){return lift()==40?"DEPLOYED":lift()==0?"FOLDED":deploying()?"DEPLOYING":"UNDEPLOYING";}
    String mode(){return !armed()?"OFF":target()>=0?"LOCKED":linked()?"REMOTE":"SPINNING";}
    boolean linked(){return (entityData.get(FLAGS)&8)!=0;}
    void flag(int bits){entityData.set(FLAGS,entityData.get(FLAGS)^bits);}
    @Override public boolean isPickable(){return true;}
    @Override public boolean canBeCollidedWith(){return true;}
    @Override public InteractionResult interact(Player p,InteractionHand hand){
        if(p.isSpectator())return InteractionResult.PASS;
        if(!level().isClientSide){
            if(p.isShiftKeyDown()&&!isVehicle()&&p.getItemInHand(hand).isEmpty()){
                var item=new ItemStack(BuiltInRegistries.ITEM.get(FlightBlocks.id(model)));
                var tag=new CompoundTag();addAdditionalSaveData(tag);
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,item,t->t.put("VehicleState",tag));
                if(!p.getInventory().add(item))p.drop(item,false);
                discard();
            }else if(!isVehicle()&&p.startRiding(this)){owner=p.getUUID();input=last=0;}
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    void input(int keys){
        int press=keys&~last;
        last=input=keys;timeout=6;
        if(buk()){
            if((press&64)!=0){flag(1);FleetAudio.play(this,deploying()?"deploy":"fold",.61f);}
            if((press&128)!=0){flag(2);FleetAudio.play(this,(entityData.get(FLAGS)&2)!=0?"radar_on":"radar_off",.38f);}
            if((press&256)!=0)setFireMode(auto()?0:2);

        }
        if((press&1024)!=0 && getFirstPassenger() instanceof Player p && rounds()<slots() && cooldown==0){
            for(var stack:p.getInventory().items){
                if(!p.isCreative()&&!stack.is(BuiltInRegistries.ITEM.get(FlightBlocks.id("vehicle_round"))))continue;
                if(!p.isCreative())stack.shrink(1);
                entityData.set(AMMO,rounds()+1);
                FleetAudio.play(this,"reload",.52f);cooldown=10;break;
            }
        }
        if((press&2048)!=0)fire();
    }
    void pick(Jet jet){
        if(!buk()||!armed()||!hostile(jet,true))return;
        if(auto()||assisted()&&!hostile(jet,false))setFireMode(0);
        if(linked())flag(8);
        FleetAudio.play(this,"contact",.38f);
        entityData.set(TARGET,jet.getId());
    }
    private void updateFriends(){
        var contacts=new CompoundTag();
        if(isVehicle()&&armed()){
            for(var j:level().getEntitiesOfClass(Jet.class,getBoundingBox().inflate(128)))
                if(j.isAlive()&&!j.onGround()&&distanceToSqr(j)<=128*128&&!hostile(j,true))
                    contacts.putBoolean(Integer.toString(j.getId()),true);
        }
        if(!contacts.equals(entityData.get(FRIENDS)))entityData.set(FRIENDS,contacts);
    }
    boolean hostile(Jet jet,boolean manual){
        if(level().isClientSide&&entityData.get(FRIENDS).contains(Integer.toString(jet.getId())))return false;
        if(!jet.isAlive()||jet.onGround()||distanceToSqr(jet)>128*128)return false;
        Entity crew=jet.getFirstPassenger();
        var p=owner==null?null:level().getPlayerByUUID(owner);
        if(crew!=null && (crew==p||crew.isAlliedTo(this)||p!=null&&crew.isAlliedTo(p)))return false;
        if(jet.getTags().contains("flightblocks:iff_friend")||jet.isAlliedTo(this)||p!=null&&jet.isAlliedTo(p))return false;
        return manual||jet.bot!=null||jet.getTags().contains("flightblocks:iff_enemy")
            ||(getTeam()!=null||p!=null&&p.getTeam()!=null)&&(jet.getTeam()!=null||crew!=null&&crew.getTeam()!=null);
    }
    private void select(boolean manual){
        if(!armed()){entityData.set(TARGET,-1);return;}
        int next=-1;
        boolean remote=false;
        if(!radar())for(var other:level().getEntitiesOfClass(Vehicle.class,getBoundingBox().inflate(32))){
            if(other.radar()&&other.armed()&&other.target()>=0&&owner!=null&&owner.equals(other.owner)
                &&level().getEntity(other.target()) instanceof Jet j&&hostile(j,manual)){
                next=j.getId();remote=true;break;
            }
        }
        if(remote!=linked())flag(8);
        if(next<0){
            var list=level().getEntitiesOfClass(Jet.class,getBoundingBox().inflate(128),j->hostile(j,manual));
            list.sort(java.util.Comparator.comparingDouble(j->distanceToSqr(j)));
            if(!list.isEmpty()){
                int i=manual?list.indexOf(level().getEntity(target()))+1:0;
                next=list.get(i%list.size()).getId();
            }
        }
        if(next>=0&&target()!=next)FleetAudio.play(this,"contact",.38f);
        entityData.set(TARGET,next);
    }
    static final int GRID_RANGE=128;
    boolean validMark(net.minecraft.core.BlockPos pos){
        return !level().isOutsideBuildHeight(pos)&&level().getWorldBorder().isWithinBounds(pos)
            &&position().distanceToSqr(Vec3.atCenterOf(pos))<=GRID_RANGE*GRID_RANGE&&level().hasChunkAt(pos);
    }
    void requestLaunch(Player p,net.minecraft.core.BlockPos pos){
        if(!iskander()||getFirstPassenger()!=p||!validMark(pos))return;
        if(!healthy()||cooldown>0||rounds()==0){
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("flightblocks.launch.wait"),true);
            return;
        }
        fire(Vec3.atCenterOf(pos));
    }
    private void fire(){fire(null);}
    private void fire(Vec3 mark){
        if(!healthy()||cooldown>0||rounds()<=0||!(level() instanceof ServerLevel world))return;
        var p=owner==null?null:world.getPlayerByUUID(owner);
        Vec3 start=position().add(0,2,0);
        Vec3 goal;
        if(buk()){
            if(radar()||!armed()||!(world.getEntity(target()) instanceof Jet j)||!hostile(j,fireMode()==0))return;
            goal=j.getBoundingBox().getCenter();
        }else{
            if(p==null||p.getVehicle()!=this)return;
            goal=mark!=null?mark:start.add(p.getLookAngle().scale(64));
        }
        var shot=VehicleRound.launch(world,start,goal,this,p);
        if(!shot)return;
        cooldown=40;entityData.set(AMMO,rounds()-1);
        if(!buk()&&!iskander())FleetAudio.impulse(this,rotor()?"rocket":model.equals("d30")?"gun":"tank");
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int n){
        end=new Vec3(x,y,z);this.yaw=yaw;this.pitch=pitch;steps=Math.clamp(n,1,3);
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide){
            previousTravel=travel;previousTurn=turn;
            double x=getX(),z=getZ(),heading=getYRot();
            if(steps>0){setPos(position().lerp(end,1d/steps));setRot(Mth.rotLerp(1f/steps,getYRot(),yaw),pitch);steps--;}
            double dx=getX()-x,dz=getZ()-z;
            if(dx*dx+dz*dz<4&&(!rotor()||Chassis.supported(this))){
                double delta=Math.toRadians(Mth.wrapDegrees(getYRot()-heading));
                travel+=Chassis.distance(dx,dz,Math.toRadians(heading)+delta*.5);
                if(buk()||model.equals("kf51_panther"))turn+=delta;
            }
            return;
        }
        if(soundDelay>0)soundDelay--;
        boolean powered=isVehicle()||armed();
        if(powered!=running){
            running=powered;
            FleetAudio.play(this,FleetAudio.profile(this)+(running?"_start":"_stop"),.55f);
            if(!rotor())FleetAudio.play(this,"cab",.29f);
        }
        if(cooldown>0)cooldown--;
        if(buk()&&waiting()!=(cooldown>0))flag(32);
        if(timeout--<=0||!isVehicle())input=last=0;
        if(buk()){
            if(tickCount%10==0)updateFriends();
            entityData.set(LIFT,Math.clamp(lift()+(deploying()?1:-1),0,40));
            boolean audible=armed()&&!isSilent();
            if(audible!=radarAudible||audible&&tickCount%10==0)
                FleetAudio.station(this,audible?FleetAudio.RUN:FleetAudio.STOP);
            radarAudible=audible;
            if(!armed())entityData.set(TARGET,-1);
            else if(tickCount%10==0){
                if(auto()||assisted()&&(!(level().getEntity(target()) instanceof Jet current)||!hostile(current,false)))select(false);
                else if(target()>=0&&(!(level().getEntity(target()) instanceof Jet j)||!hostile(j,true)))entityData.set(TARGET,-1);
                if(auto()&&!radar())fire();
            }
        }
        boolean drive=lift()==0&&isVehicle()&&healthy();
        if(drive)setYRot(getYRot()+((input>>3&1)-(input>>2&1))*3);
        double throttle=drive?((input&1)-(input>>1&1))*(rotor()?.64:.24):0;
        double vertical=rotor()&&drive?((input>>4&1)-(input>>5&1))*.34:Math.max(-1,getDeltaMovement().y-.06);
        var speed=getDeltaMovement().lerp(Vec3.directionFromRotation(0,getYRot()).scale(throttle).add(0,vertical,0),rotor()?.16:.38);
        if(!rotor()){
            boolean rolling=speed.horizontalDistance()>.09;
            if(moving&&!rolling)FleetAudio.play(this,"brake",.39f);
            if(rolling&&onGround()&&tickCount%22==0&&level().getBlockState(blockPosition().below()).is(net.minecraft.tags.BlockTags.DIRT))
                FleetAudio.play(this,"dirt",.26f);
            moving=rolling;
        }
        move(MoverType.SELF,speed);
        if(horizontalCollision&&speed.horizontalDistance()>.12&&soundDelay==0){
            FleetAudio.play(this,"hull",.58f);soundDelay=15;
        }
        setDeltaMovement(speed.x,verticalCollision?0:speed.y,speed.z);
    }
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource src,float amount){
        if(level().isClientSide||isRemoved()||isInvulnerableTo(src)||amount<=0)return false;
        if(soundDelay==0){FleetAudio.play(this,amount>15?"tear":"metal",.52f);soundDelay=5;}
        if(health()>20&&health()-amount<=20)FleetAudio.play(this,"alarm",.45f);
        entityData.set(HP,Math.max(0,health()-Mth.ceil(amount)));
        if(health()==0){
            discard();
            if(level() instanceof ServerLevel world)AircraftBlast.effect(world,this,position(),2,false);
        }
        return true;
    }
    @Override protected void addAdditionalSaveData(CompoundTag t){
        t.putInt("HealthFB",health());t.putInt("AmmoFB",rounds());t.putInt("ModeFB",entityData.get(FLAGS)&87);
        t.putInt("LiftFB",lift());if(owner!=null)t.putUUID("CrewFB",owner);
    }
    @Override protected void readAdditionalSaveData(CompoundTag t){
        if(t.contains("HealthFB"))entityData.set(HP,Math.clamp(t.getInt("HealthFB"),1,100));
        if(t.contains("AmmoFB"))entityData.set(AMMO,Math.clamp(t.getInt("AmmoFB"),0,slots()));
        entityData.set(FLAGS,t.getInt("ModeFB")&87);entityData.set(LIFT,Math.clamp(t.getInt("LiftFB"),0,40));
        if(t.hasUUID("CrewFB"))owner=t.getUUID("CrewFB");
    }
}
