package flightblocks;

import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Ground vehicles and the helicopter. Deployment, crew, ammunition and damage are server-owned. */
final class Vehicle extends Entity {
    private static final EntityDataAccessor<Integer> FLAGS=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HP=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AMMO=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFT=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> TURRET=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TILT=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> SHELLS=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WHEEL=SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.FLOAT);
    static final byte GUN=91,ROCKET=92;
    /** Driver of a vehicle with a real cab: his eye, and the way in from the ground. Right, up and back from the middle of the hull. */
    record Cab(Vec3 eye,Vec3 ground,Vec3 sill,Vec3 inside){}
    private static final Cab TRUCK=new Cab(new Vec3(-.5625,2.80,-3.60),new Vec3(-2.15,0,-4.05),new Vec3(-1.55,1.12,-4.05),new Vec3(-.95,1.05,-3.90));
    private static final Cab HATCH=new Cab(new Vec3(-.625,1.94,-3.375),new Vec3(-2.50,0,-3.25),new Vec3(-1.35,2.22,-3.25),new Vec3(-.625,2.24,-3.25));
    /** Eyes of the three operators, from left to right, in the compartment behind the cab. They look at the console in front of them. */
    private static final Vec3[] OPERATORS={new Vec3(-.7625,2.675,-.975),new Vec3(0,2.675,-.975),new Vec3(.7625,2.675,-.975)};
    @SuppressWarnings("unchecked") private static final EntityDataAccessor<Integer>[] CREW=new EntityDataAccessor[]{
        SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT),SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT),SynchedEntityData.defineId(Vehicle.class,EntityDataSerializers.INT)};
    final Cab cab;
    final Dashboard dash=new Dashboard();
    final AirDefense air;
    final GroundDrive drive;
    final String model;
    private int cooldown,input,timeout;
    /** Keys of every seat on the tick before. */
    private final int[] last=new int[4];
    private UUID owner;
    private Vec3 end;
    private float yaw,pitch;
    private int steps;
    double travel,previousTravel,turn,previousTurn;
    float wheelAngle(Chassis.Wheel w,float t){
        return Chassis.angle(w,Mth.lerp(t,previousTravel,travel),Mth.lerp(t,previousTurn,turn),Chassis.scale(model));
    }
    // Client pose of the moving parts.
    final float[] doors=new float[3],oldDoors=new float[3];
    private float spin;
    float seenTurret,oldTurret,seenTilt,oldTilt,seenSteer,oldSteer,raise,oldRaise,scan,oldScan,park,oldPark,cells,oldCells;
    final BatteryMotion battery;
    @Override public void handleEntityEvent(byte event){
        if(event==GUN&&level().isClientSide){
            GunVoice.shot(this,"twin");
            battery.shot();
            BatteryFx.guns(this);
        }
        else if(event==ROCKET&&level().isClientSide&&battery!=null)BatteryFx.launch(this,battery.launch());
        else if(event==ROCKET&&level().isClientSide)MissileFx.tube(level(),mount().add(aimDirection().scale(-2.1)),aimDirection());
        else super.handleEntityEvent(event);
    }
    private boolean running,moving,radarAudible;
    private int soundDelay;
    Vehicle(EntityType<?> type,Level level,String name){
        super(type,level);model=name;
        var spec=AirDefense.spec(name);
        cab=pantsir()?TRUCK:tor()?HATCH:null;
        air=spec==null?null:new AirDefense(this,spec);
        battery=pantsir()||tor()?new BatteryMotion(this):null;
        // On the march the turret looks back over the tail.
        if(pantsir())entityData.set(TURRET,180f);
        drive=rotor()?null:new GroundDrive(GroundDrive.of(name));
        entityData.set(AMMO,slots());
        if(spec!=null){entityData.set(SHELLS,spec.shells());entityData.set(TILT,spec.rest());}
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(TURRET,0f).define(TILT,0f).define(SHELLS,0).define(WHEEL,0f).define(FLAGS,0).define(HP,100).define(AMMO,0).define(TARGET,-1).define(LIFT,0);
        for(var seat:CREW)b.define(seat,-1);
    }
    boolean iskander(){return model.startsWith("iskander_");}
    boolean buk(){return model.startsWith("buk");}
    boolean pantsir(){return model.equals("pantsir_s1");}
    boolean tor(){return model.equals("tor_m2");}
    /** Middle of the twin barrels on one side, from the gun pivot. */
    static Vec3 muzzle(int side){return new Vec3(side*.83,0,3.4);}
    /** Middle of a cell of the Tor, seen from the turret pivot. */
    static Vec3 cell(int n){return new Vec3((n%2==0?1:-1)*(n<8?.25:.53),0,.68-.4125*(n/2%4));}
    /** Middle of a launch tube of the Pantsir, forward is counted from the gun pivot. */
    static Vec3 tube(int n,double forward){return new Vec3((n%2==0?1:-1)*(n%4<2?1.36:1.10),-.26+.266*(n/4),forward);}
    boolean cells(){return (entityData.get(FLAGS)&512)!=0;}
    void cells(boolean open){if(cells()!=open)flag(512);}
    boolean sam(){return air!=null;}
    boolean rotor(){return model.equals("helicopter");}
    boolean radar(){return model.equals("buk_radar");}
    int slots(){return sam()?air.spec.tubes():rotor()?6:model.startsWith("iskander")?2:8;}
    int rounds(){return entityData.get(AMMO);}
    int health(){return entityData.get(HP);}
    int lift(){return entityData.get(LIFT);}
    int target(){return entityData.get(TARGET);}
    void target(int id){entityData.set(TARGET,id);}
    int shells(){return entityData.get(SHELLS);}
    void shells(int n){entityData.set(SHELLS,Math.max(0,n));}
    float turretYaw(){return entityData.get(TURRET);}
    float turretPitch(){return entityData.get(TILT);}
    void turret(float yaw,float pitch){entityData.set(TURRET,yaw);entityData.set(TILT,pitch);}
    float wheel(){return entityData.get(WHEEL);}
    UUID owner(){return owner;}
    boolean friendly(Vehicle other){return owner!=null&&owner.equals(other.owner)||isAlliedTo(other);}
    void launched(){entityData.set(AMMO,rounds()-1);level().broadcastEntityEvent(this,ROCKET);}
    // Turret pivot in blocks: height and distance behind the middle of the hull.
    private double pivotY(){return pantsir()?3.35:tor()?2.19:2.5;}
    private double pivotZ(){return pantsir()?-1.47:tor()?.17:.2;}
    Vec3 mount(){return position().add(Vec3.directionFromRotation(0,getYRot()).scale(pivotZ())).add(0,pivotY(),0)
        .add(pantsir()?Vec3.directionFromRotation(0,getYRot()+turretYaw()).scale(-.905):Vec3.ZERO);}
    Vec3 aimDirection(){return Vec3.directionFromRotation(-turretPitch(),getYRot()+turretYaw());}
    /** Point given right, up and forward of the turret pivot, turned with the launcher. */
    Vec3 local(Vec3 offset){
        Vec3 f=aimDirection(),side=Vec3.directionFromRotation(0,getYRot()+turretYaw()+90);
        return mount().add(side.scale(offset.x)).add(f.scale(offset.z)).add(side.cross(f).scale(offset.y));
    }
    boolean healthy(){return health()>20;}
    boolean auto(){return radar()?(entityData.get(FLAGS)&64)==0:(entityData.get(FLAGS)&4)!=0;}
    boolean assisted(){return (entityData.get(FLAGS)&16)!=0;}
    int fireMode(){return auto()?2:assisted()?1:0;}
    boolean waiting(){return (entityData.get(FLAGS)&32)!=0;}
    void setFireMode(int mode){
        int bits=entityData.get(FLAGS)&~(4|16|64);
        if(radar()&&mode==0)bits|=64;
        entityData.set(FLAGS,bits|(mode==2?4:mode==1?16:0));
    }
    /** 0 to 2 fire mode, 3 missile at the expected track, 4 deploy or fold, 5 radar. */
    void consoleAction(int action,int expected,ServerPlayer gunner){
        if(!sam()||!healthy())return;
        switch(action){
            case 0,1,2 -> {if(armed()&&!(radar()&&action==1))setFireMode(action);}
            case 3 -> {if(target()==expected)order(gunner);}
            case 4 -> deployKey();
            case 5 -> radarKey();
            default -> {}
        }
    }
    private void order(ServerPlayer gunner){
        String problem=air.launch(level().getEntity(target()),gunner);
        if(problem!=null&&gunner!=null)gunner.displayClientMessage(net.minecraft.network.chat.Component.translatable("flightblocks.sam."+problem),true);
    }
    private void deployKey(){flag(1);FleetAudio.play(this,deploying()?"deploy":"fold",.61f);}
    private void radarKey(){flag(2);FleetAudio.play(this,(entityData.get(FLAGS)&2)!=0?"radar_on":"radar_off",.38f);}
    boolean powered(){return (entityData.get(FLAGS)&2)!=0;}
    boolean deploying(){return (entityData.get(FLAGS)&1)!=0;}
    boolean armed(){return healthy()&&lift()==40&&(entityData.get(FLAGS)&2)!=0;}
    String deploy(){return lift()==40?"DEPLOYED":lift()==0?"FOLDED":deploying()?"DEPLOYING":"UNDEPLOYING";}
    String mode(){return !armed()?"OFF":target()>=0?"LOCKED":"SPINNING";}
    void flag(int bits){entityData.set(FLAGS,entityData.get(FLAGS)^bits);}
    @Override public boolean isPickable(){return true;}
    @Override public boolean canBeCollidedWith(){return true;}
    @Override public InteractionResult interact(Player p,InteractionHand hand){
        if(p.isSpectator())return InteractionResult.PASS;
        if(!level().isClientSide){
            if(load(p,p.getItemInHand(hand)))return InteractionResult.CONSUME;
            if(p.isShiftKeyDown()&&!isVehicle()&&p.getItemInHand(hand).isEmpty()){
                var item=new ItemStack(BuiltInRegistries.ITEM.get(FlightBlocks.id(model)));
                var tag=new CompoundTag();addAdditionalSaveData(tag);
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,item,t->t.put("VehicleState",tag));
                if(!p.getInventory().add(item))p.drop(item,false);
                discard();
            }else if(cab!=null)board((net.minecraft.server.level.ServerPlayer)p);
            else if(!isVehicle()&&p.startRiding(this)){owner=p.getUUID();idle();}
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    boolean leaving;
    Vec3 cabin(Vec3 p,float yaw){
        Vec3 f=Vec3.directionFromRotation(0,yaw),side=Vec3.directionFromRotation(0,yaw+90);
        return side.scale(p.x).add(0,p.y,0).add(f.scale(-p.z));
    }
    /** Attitude of the drawn body: the ground, and the sway from its own fire. */
    org.joml.Quaternionf body(float t){
        float nose=Mth.lerp(t,drive.oldPitch,drive.pitch),side=Mth.lerp(t,drive.oldRoll,drive.roll);
        if(battery!=null){nose+=battery.nose(t);side+=battery.side(t);}
        return Jet.attitude(getViewYRot(t),-nose,-side);
    }
    /** The same point on the drawn body, which leans and sinks with the ground. */
    Vec3 seen(Vec3 p,float t){
        var q=body(t);
        return Jet.transform(p,q).add(0,Mth.lerp(t,drive.oldSink,drive.sink),0);
    }
    // ---- Crew. Seat 0 drives, 1 to 3 are the operators of the Pantsir.
    int seat(Entity e){for(int i=0;i<CREW.length;i++)if(entityData.get(CREW[i])==e.getId())return i+1;return 0;}
    private Entity seated(int seat){for(var p:getPassengers())if(seat(p)==seat)return p;return null;}
    boolean operators(){for(var p:getPassengers())if(seat(p)>0)return true;return false;}
    /** Who works the radar and the weapons: an operator, or the driver while no operator is aboard. */
    Entity gunner(){for(int i=1;i<=CREW.length;i++){var p=seated(i);if(p!=null)return p;}return getFirstPassenger();}
    boolean commands(Entity e){return hasPassenger(e)&&(seat(e)>0||!operators());}
    Vec3 eye(Entity rider){int n=seat(rider);return n==0?cab.eye:OPERATORS[n-1];}
    private void idle(){input=0;java.util.Arrays.fill(last,0);}
    @Override protected boolean canAddPassenger(Entity e){return pantsir()?getPassengers().size()<4:super.canAddPassenger(e);}
    @Override protected void removePassenger(Entity e){
        super.removePassenger(e);
        if(!level().isClientSide)for(var seat:CREW)if(entityData.get(seat)==e.getId())entityData.set(seat,-1);
    }
    /** Seats of players who come back after a restart: one stays at the wheel, the others move to the console. */
    private void order(){
        boolean wheel=false;
        for(var p:getPassengers())if(seat(p)==0){
            if(wheel)for(var seat:CREW)if(entityData.get(seat)==-1){entityData.set(seat,p.getId());break;}
            wheel=true;
        }
    }

    /** 0 the cab, 1 the left and 2 the right door of the operators. */
    private static final int[] DOORS={128,1024,2048};
    boolean door(int n){return (entityData.get(FLAGS)&DOORS[n])!=0;}
    private void door(int n,boolean open){if(door(n)!=open){flag(DOORS[n]);FleetAudio.play(this,open?"door_open":"door_close",.7f);}}
    private int doorOf(int seat){return seat==0?0:seat==3?2:1;}
    private Climb.Route route(ServerPlayer p,Vec3 start,int seat,int door){
        int side=door==2?1:-1;
        Vec3[] way=door==0?new Vec3[]{cab.ground,cab.sill,cab.inside,cab.eye}
            :new Vec3[]{new Vec3(side*2.30,0,-1.53),new Vec3(side*1.62,1.12,-1.53),new Vec3(side*1.0,1.05,-1.35),OPERATORS[seat-1]};
        for(int i=0;i<4;i++)way[i]=position().add(cabin(way[i],getYRot()));
        way[3]=way[3].subtract(0,p.getEyeHeight(),0);
        int approach=Math.max(14,Climb.pace(start.distanceTo(way[0]),.115)),up=Climb.pace(way[0].distanceTo(way[1]),.062);
        return new Climb.Route(new Vec3[]{start,way[0],way[1],way[2],way[3]},new int[]{approach,up,Math.max(14,Climb.pace(way[1].distanceTo(way[2]),.05)),Math.max(16,Climb.pace(way[2].distanceTo(way[3]),.045))},getYRot(),side,approach+up-10,false,true);
    }
    /** The cab from the front of the vehicle, the compartment of the operators from everywhere else. */
    private int wanted(Player p){
        Vec3 d=p.position().subtract(position());
        double ahead=d.dot(Vec3.directionFromRotation(0,getYRot())),right=d.dot(Vec3.directionFromRotation(0,getYRot()+90));
        if(!pantsir()||ahead>2.9)return seated(0)==null?0:-1;
        for(int n:right>0?new int[]{3,2,1}:new int[]{1,2,3})if(seated(n)==null)return n;
        return -1;
    }
    private void board(ServerPlayer p){
        if(Climb.busy(p)||p.isShiftKeyDown()||hasPassenger(p))return;
        int seat=wanted(p);
        if(seat<0){Avionics.note(p,"Место занято");return;}
        if(getDeltaMovement().horizontalDistanceSqr()>1e-3){Avionics.note(p,"Подождите остановки");return;}
        int door=doorOf(seat==2&&p.position().subtract(position()).dot(Vec3.directionFromRotation(0,getYRot()+90))>0?3:seat);
        door(door,true);
        Climb.start(p,this,route(p,p.position(),seat,door),()->seated(seat)==null,()->{
            if(seat>0)entityData.set(CREW[seat-1],p.getId());
            if(p.startRiding(this)){if(owner==null||getPassengers().size()==1)owner=p.getUUID();if(seat==0)idle();}
            else if(seat>0)entityData.set(CREW[seat-1],-1);
            door(door,false);
        });
    }
    void leave(ServerPlayer p){
        if(getDeltaMovement().horizontalDistanceSqr()>1e-3){Avionics.note(p,"Остановите машину");return;}
        int seat=seat(p),door=doorOf(seat);
        Vec3 at=position().add(cabin(eye(p),getYRot())).subtract(0,p.getEyeHeight(),0);
        leaving=true;p.stopRiding();leaving=false;
        p.teleportTo(at.x,at.y,at.z);
        door(door,true);
        Vec3 out=door==0?cab.ground.add(-.5,0,0):new Vec3(door==2?2.8:-2.8,0,-1.53);
        Climb.start(p,this,route(p,position().add(cabin(out,getYRot())),seat,door).back(p.getYRot()),()->true,()->door(door,false));
    }
    @Override protected void positionRider(Entity rider,MoveFunction move){
        if(cab==null){super.positionRider(rider,move);return;}
        Vec3 p=position().add(cabin(eye(rider),getYRot()));
        move.accept(rider,p.x,p.y-rider.getEyeHeight(),p.z);
    }
    /** Loading by hand: one missile per click into the next free tube, one belt box into the guns. */
    private boolean load(Player p,ItemStack stack){
        if(!sam()||stack.isEmpty())return false;
        boolean round=air.spec.round()!=null&&stack.is(BuiltInRegistries.ITEM.get(air.spec.round().itemId()));
        boolean belt=air.spec.shells()>0&&stack.is(BuiltInRegistries.ITEM.get(FlightBlocks.id("vehicle_round")));
        if(!round&&!belt)return false;
        String note=null;
        if(getDeltaMovement().horizontalDistanceSqr()>1e-3||cooldown>0)note="wait";
        else if(round&&rounds()>=slots()||belt&&shells()>=air.spec.shells())note="full";
        if(note==null){
            if(round&&tor())air.open(45);
            if(round)entityData.set(AMMO,rounds()+1);else shells(Math.min(air.spec.shells(),shells()+350));
            stack.consume(1,p);
            FleetAudio.play(this,"reload",.6f);cooldown=8;
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("flightblocks.sam.loaded",round?rounds():shells(),round?slots():air.spec.shells()),true);
        }else p.displayClientMessage(net.minecraft.network.chat.Component.translatable("flightblocks.sam."+note),true);
        return true;
    }
    void input(int keys){input(getFirstPassenger(),keys);}
    void input(Entity from,int keys){
        int seat=from==null?0:seat(from),press=keys&~last[seat];
        last[seat]=keys;
        if(seat==0){input=keys;timeout=6;}
        if(sam()){
            if(from!=null&&!commands(from))return;
            if((press&64)!=0)deployKey();
            if((press&128)!=0)radarKey();
            if((press&256)!=0)setFireMode(auto()?0:2);
            if((press&2048)!=0)order(from instanceof ServerPlayer p?p:null);
            air.trigger|=(keys&4096)!=0;
            return;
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
        if(p==null||p.getVehicle()!=this)return;
        Vec3 goal=mark!=null?mark:start.add(p.getLookAngle().scale(64));
        var shot=VehicleRound.launch(world,start,goal,this,p);
        if(!shot)return;
        cooldown=40;entityData.set(AMMO,rounds()-1);
        if(!iskander())FleetAudio.impulse(this,rotor()?"rocket":model.equals("d30")?"gun":"tank");
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int n){
        end=new Vec3(x,y,z);this.yaw=yaw;this.pitch=pitch;steps=Math.clamp(n,1,3);
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide){
            previousTravel=travel;previousTurn=turn;
            for(int i=0;i<3;i++){oldDoors[i]=doors[i];doors[i]=Mth.approach(doors[i],door(i)?1:0,.075f);}
            oldTurret=seenTurret;oldTilt=seenTilt;oldSteer=seenSteer;oldRaise=raise;oldScan=scan;oldPark=park;
            oldCells=cells;cells=Mth.approach(cells,cells()?1:0,.10f);
            double x=getX(),y=getY(),z=getZ(),heading=getYRot();
            if(steps>0){setPos(position().lerp(end,1d/steps));setRot(Mth.rotLerp(1f/steps,getYRot(),yaw),pitch);steps--;}
            double dx=getX()-x,dz=getZ()-z;
            boolean grounded=Chassis.supported(this);
            if(dx*dx+dz*dz<4&&(!rotor()||grounded)){
                double delta=Math.toRadians(Mth.wrapDegrees(getYRot()-heading));
                travel+=Chassis.distance(dx,dz,Math.toRadians(heading)+delta*.5);
                if(drive!=null&&drive.profile.tracked())turn+=delta;
            }
            if(drive!=null){drive.settle(level(),position(),getYRot(),grounded||Math.abs(getY()-y)<.6);drive.suspend(getY()-y);}
            // Ease the synced angles, the server sends them once per tick at most.
            seenTurret+=Mth.wrapDegrees(turretYaw()-seenTurret)*.5f;
            seenTilt+=(turretPitch()-seenTilt)*.5f;
            seenSteer+=(wheel()-seenSteer)*.4f;
            raise+=(lift()/40f-raise)*.35f;
            // The search antenna needs four seconds for a turn, as on the films, and stops facing forward.
            // It gathers speed for almost two seconds and brakes as long.
            if(armed()){spin=Math.min(4.5f,spin+.13f);scan+=spin;}
            else if(scan!=0){
                float left=(float)Math.ceil(scan/360)*360-scan;
                if(left<60&&spin<4.4f||left<78)spin=Mth.clamp((float)Math.sqrt(2*.13*left),.35f,Math.max(spin,.35f));
                else spin=Math.max(spin,3);
                scan=left<=spin+.02f?0:scan+spin;
                if(scan==0){oldScan=0;spin=0;}
            }
            if(scan>=720){scan-=720;oldScan-=720;}
            boolean still=lift()==40&&Math.abs(travel-previousTravel)<.002;
            park+=((still?1:0)-park)*(still?.07f:.3f);
            if(battery!=null)battery.tick();
            if(cab!=null){
                double go=travel-previousTravel;
                dash.tick(new Dashboard.State(isVehicle()||armed(),go,Math.toRadians(Mth.wrapDegrees(getYRot()-heading)),drive.profile.top(),
                    Mth.wrapDegrees(seenTurret-oldTurret),health(),lift(),armed(),slots()==0?1:rounds()/(double)slots()),tickCount);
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
        if(sam()&&waiting()!=air.waiting())flag(32);
        if(timeout--<=0||seated(0)==null){input=0;last[0]=0;}
        if(pantsir()&&tickCount%20==0)order();
        if(sam()){
            entityData.set(LIFT,Math.clamp(lift()+(deploying()?1:-1),0,40));
            boolean audible=armed()&&!isSilent();
            if(audible!=radarAudible||audible&&tickCount%10==0)
                FleetAudio.station(this,audible?FleetAudio.RUN:FleetAudio.STOP);
            radarAudible=audible;
            air.tick((ServerLevel)level());
        }
        if(this.drive!=null){roll();return;}
        boolean drive=isVehicle()&&healthy();
        if(drive)setYRot(getYRot()+((input>>3&1)-(input>>2&1))*3);
        double throttle=drive?((input&1)-(input>>1&1))*.64:0;
        double vertical=drive?((input>>4&1)-(input>>5&1))*.34:Math.max(-1,getDeltaMovement().y-.06);
        var speed=getDeltaMovement().lerp(Vec3.directionFromRotation(0,getYRot()).scale(throttle).add(0,vertical,0),.16);
        move(MoverType.SELF,speed);
        if(horizontalCollision&&speed.horizontalDistance()>.12&&soundDelay==0){
            FleetAudio.play(this,"hull",.58f);soundDelay=15;
        }
        setDeltaMovement(speed.x,verticalCollision?0:speed.y,speed.z);
    }
    @Override public float maxUpStep(){return drive==null?0:Math.abs(drive.speed)<.62?1.05f:.55f;}
    /** Ground drive: engine, steering, grip and the climb over single blocks. */
    private void roll(){
        // The Buk stands still while its launcher is up. The Pantsir and the Tor may creep and fire on the move.
        boolean crewed=seated(0)!=null&&healthy();
        double limit=lift()==0?9:pantsir()?.26:tor()?.20:0;
        double gas=crewed&&limit>0?(input&1)-(input>>1&1):0,wheel=crewed&&limit>0?(input>>3&1)-(input>>2&1):0;
        var below=level().getBlockState(getBlockPosBelowThatAffectsMyMovement());
        double firm=onGround()||isInWater()?GroundDrive.firmness(below,isInWater(),drive.profile.tracked()):.35;
        drive.settle(level(),position(),getYRot(),onGround());
        double change=drive.step(onGround()||isInWater()?gas:0,wheel,!crewed||(input&16)!=0||limit==0,firm,drive.slope()*Math.signum(drive.speed==0?1:drive.speed),limit);
        if(onGround()||isInWater())setYRot(Mth.wrapDegrees(getYRot()+(float)Math.toDegrees(change)));
        entityData.set(WHEEL,(float)Math.round(Math.toDegrees(drive.steer)*4)/4);
        Vec3 ahead=Vec3.directionFromRotation(0,getYRot()).scale(drive.speed);
        // Tyres slide a little before they follow the nose.
        Vec3 old=getDeltaMovement();
        double follow=onGround()?.62:.03;
        Vec3 want=new Vec3(old.x+(ahead.x-old.x)*follow,Math.max(-1.6,old.y-(isInWater()?.02:.08)),old.z+(ahead.z-old.z)*follow);
        boolean rolling=Math.abs(drive.speed)>.05;
        if(moving&&!rolling)FleetAudio.play(this,"brake",.39f);
        if(rolling&&onGround()&&tickCount%22==0&&below.is(net.minecraft.tags.BlockTags.DIRT))FleetAudio.play(this,"dirt",.26f);
        moving=rolling;
        double y=getY();
        move(MoverType.SELF,want);
        double climbed=getY()-y;
        if(climbed>.4)drive.speed*=.86; // A kerb costs momentum.
        if(horizontalCollision&&Math.abs(drive.speed)>.05&&climbed<.2){
            if(soundDelay==0&&Math.abs(drive.speed)>.12){FleetAudio.play(this,"hull",.58f);soundDelay=15;}
            drive.crash();
        }
        setDeltaMovement(horizontalCollision?0:want.x,verticalCollision?0:want.y,horizontalCollision?0:want.z);
        ram();
    }
    /** A rolling vehicle shoves and hurts whatever stands in front of it. */
    private void ram(){
        if(Math.abs(drive.speed)<.16)return;
        Vec3 heading=Vec3.directionFromRotation(0,getYRot()).scale(Math.signum(drive.speed));
        for(var e:level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(.7).move(heading.scale(1.6)),e->e.getRootVehicle()!=this&&!e.isAlliedTo(this))){
            if(e.hurtTime>0)continue;
            e.hurt(damageSources().cramming(),(float)(Math.abs(drive.speed)*16));
            e.push(heading.x*.7,.25,heading.z*.7);
        }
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
        t.putInt("LiftFB",lift());t.putInt("ShellsFB",shells());if(owner!=null)t.putUUID("CrewFB",owner);
    }
    @Override protected void readAdditionalSaveData(CompoundTag t){
        if(t.contains("HealthFB"))entityData.set(HP,Math.clamp(t.getInt("HealthFB"),1,100));
        if(t.contains("AmmoFB"))entityData.set(AMMO,Math.clamp(t.getInt("AmmoFB"),0,slots()));
        entityData.set(FLAGS,t.getInt("ModeFB")&87);entityData.set(LIFT,Math.clamp(t.getInt("LiftFB"),0,40));
        if(sam()&&t.contains("ShellsFB"))shells(Math.min(air.spec.shells(),t.getInt("ShellsFB")));
        if(t.hasUUID("CrewFB"))owner=t.getUUID("CrewFB");
    }
}
