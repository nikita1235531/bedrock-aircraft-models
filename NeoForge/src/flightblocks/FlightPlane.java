package flightblocks;

import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import org.joml.Vector3f;
import com.atsuishio.superbwarfare.data.vehicle.subdata.EngineInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import com.atsuishio.superbwarfare.entity.vehicle.A10Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

final class FlightPlane extends A10Entity implements SpeedProfile {
    // Respect lower client entity-distance settings and retain vanilla scaling beyond this floor.
    @Override public boolean shouldRenderAtSqrDistance(double distanceSquared) {
        double range = 512.0 * Math.min(1.0, getViewScale());
        return distanceSquared < range * range || super.shouldRenderAtSqrDistance(distanceSquared);
    }

    private final Throttle throttleControl = new Throttle();

    @Override public double flightblocks$cruiseKmh() {
        return getEngineInfo() instanceof EngineInfo.Aircraft engine
            ? SpeedProfile.cruise(engine.getSpeedRate()) : 700;
    }

    FlightPlane(EntityType<A10Entity> type, Level level) {
        super(type, level);
    }

    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> FOLD =
        net.minecraft.network.syncher.SynchedEntityData.defineId(FlightPlane.class,net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> DAMAGE =
        net.minecraft.network.syncher.SynchedEntityData.defineId(FlightPlane.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    private static final net.minecraft.network.syncher.EntityDataAccessor<java.util.Optional<net.minecraft.core.BlockPos>> WAYPOINT =
        net.minecraft.network.syncher.SynchedEntityData.defineId(FlightPlane.class,net.minecraft.network.syncher.EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Long> WINGS =
        net.minecraft.network.syncher.SynchedEntityData.defineId(FlightPlane.class,net.minecraft.network.syncher.EntityDataSerializers.LONG);
    long wings(){return entityData.get(WINGS);}
    WingDamage wingLayout(){return isMig()?WingDamage.MIG:isSu24()?WingDamage.FENCER:WingDamage.FLANKER;}
    // Send the integrated state. A late observer cannot reconstruct the flight from time alone.
    private static final EntityDataAccessor<Boolean> TRICK=SynchedEntityData.defineId(FlightPlane.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3f> ATTITUDE=SynchedEntityData.defineId(FlightPlane.class,EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> VELOCITY=SynchedEntityData.defineId(FlightPlane.class,EntityDataSerializers.VECTOR3);
    private Maneuver maneuver;
    private long nextTrick;
    private int trickPilot,nextTrickNotice;
    private Aerobatics profile(){return isMig()?Aerobatics.MIG:isSu24()?Aerobatics.FENCER:
        isSu34()?Aerobatics.FULLBACK:Aerobatics.FLANKER;}
    private static final EntityDataAccessor<Integer> STRESS =
        SynchedEntityData.defineId(FlightPlane.class,EntityDataSerializers.INT);
    private final FlightStress stress=new FlightStress();
    int hullHeat(){return entityData.get(STRESS)&255;}
    int strain(){return (entityData.get(STRESS)>>8)&255;}
    boolean overheated(){return (entityData.get(STRESS)&65536)!=0;}
    boolean blackout(){return (entityData.get(STRESS)&131072)!=0;}

    final FlightLoads loads=new FlightLoads();
    boolean tailGone(){return AirframeHealth.health(damage(),AirframeHealth.TAIL)==0;}
    private boolean readyForTrick(){
        return !blackout() && !onGround() && !isInFluidType() && !isWreck() && !getLoiterActive()
            && !folded() && getSynchedGearRot()>.95f && getPower()>0 && getEnergy()>0
            && !getMainEngineDamaged() && !getSubEngineDamaged() && getHealth()>.3f*getMaxHealth()
            && !tailGone() && !WingDamage.jammed(wings(),0) && !WingDamage.jammed(wings(),1)
            && !WingDamage.broken(wings(),0) && !WingDamage.broken(wings(),1);
    }
    void startTrick(ServerPlayer player,Maneuver.Kind kind){
        long now=level().getGameTime();
        if(player!=getFirstPassenger() || getSeatIndex(player)!=0 || entityData.get(TRICK))return;
        double speed=getDeltaMovement().length();
        if(now<nextTrick || !readyForTrick() || !kind.accepts(speed,getRoll(),getXRot())){
            if(tickCount>=nextTrickNotice){
                nextTrickNotice=tickCount+10;
                player.displayClientMessage(now<nextTrick
                    ?Component.translatable("flightblocks.trick.wait",(nextTrick-now+19)/20)
                    :Component.translatable("flightblocks.trick.blocked",(int)Math.ceil(kind.minimum*72)),true);
            }
            return;
        }
        trickPilot=player.getId();
        var controls = getEngineInfo() instanceof EngineInfo.Aircraft engine
                ? new Maneuver.Controls(engine.getPitchSpeed(), engine.getRollSpeed(), engine.getYawSpeed(),
                        engine.getLiftSpeed(), engine.getSpeedRate(), engine.getResistance())
                : Maneuver.Controls.defaults(profile());
        maneuver = new Maneuver(profile(), kind, getYRot(), -getXRot(), getRoll(), controls);
        entityData.set(ATTITUDE,new Vector3f(getYRot(),getXRot(),getRoll()));
        entityData.set(VELOCITY,getDeltaMovement().toVector3f());
        loads.reset();
        entityData.set(TRICK,true);
        player.displayClientMessage(Component.translatable("key.flightblocks."+kind.key),true);
    }

    private void stopTrick(){
        maneuver=null;
        nextTrick=level().getGameTime()+60;
        entityData.set(TRICK,false);
    }

    private void flyTrick(Vec3 incoming,float throttle){
        double gravity=computed().getGravity();
        if(!level().isClientSide){
            var pilot=getFirstPassenger();
            if(maneuver==null || !readyForTrick() || pilot==null || pilot.getId()!=trickPilot || getSeatIndex(pilot)!=0){
                stopTrick();
                return;
            }
            double surface=AirframeHealth.authority(damage(),1);
            double tail=.55+.0045*AirframeHealth.health(damage(),AirframeHealth.TAIL);
            Vec3 v=maneuver.advance(incoming,throttle,surface,tail,gravity);
            entityData.set(ATTITUDE,new Vector3f((float)maneuver.gameYaw(),(float)maneuver.gamePitch(),(float)maneuver.gameRoll()));
            entityData.set(VELOCITY,v.toVector3f());
        }
        var angles=entityData.get(ATTITUDE);
        float pitch=net.minecraft.util.Mth.wrapDegrees(angles.y);
        // Keep the previous pose in the same Euler chart through the half roll.
        if(Math.abs(net.minecraft.util.Mth.wrapDegrees(yRotO-angles.x))>120){
            xRotO=-180-xRotO;
            yRotO+=180;
            setPrevRoll(getPrevRoll()+180);
        }
        xRotO=pitch+net.minecraft.util.Mth.wrapDegrees(xRotO-pitch);
        yRotO=angles.x+net.minecraft.util.Mth.wrapDegrees(yRotO-angles.x);
        setPrevRoll(angles.z+net.minecraft.util.Mth.wrapDegrees(getPrevRoll()-angles.z));
        setXRot(pitch);
        setYRot(angles.x);
        setRoll(angles.z);
        // SBW subtracts gravity after travel(). It is already integrated in FlightForces.
        if(!level().isClientSide || isControlledByLocalInstance()){
            var v=entityData.get(VELOCITY);
            Vec3 velocity = new Vec3(v.x, v.y, v.z);
            Vec3 acceleration = velocity.subtract(incoming).add(0, gravity, 0);
            loads.measure(acceleration.dot(getUpVec(1)), gravity);
            setDeltaMovement(v.x,v.y+gravity,v.z);
        }
    }
    private float lastHull=-1;
    private double repairCredit;
    int damage(){return entityData.get(DAMAGE);}
    net.minecraft.core.BlockPos waypoint(){return entityData.get(WAYPOINT).orElse(null);}
    void waypoint(net.minecraft.core.BlockPos pos){entityData.set(WAYPOINT,java.util.Optional.ofNullable(pos));}
    boolean navigator(Player player){return isSu24() && getSeatIndex(player)==1;}

    private int impactId=-1;
    private long impactTick=-1;
    private Vec3 impactPos;

    void recordImpact(net.minecraft.world.entity.projectile.Projectile projectile,Vec3 at){
        impactId=projectile.getId();
        impactTick=level().getGameTime();
        impactPos=at;
    }

    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount){
        float before=getHealth();
        boolean applied=super.hurt(source,amount);
        float loss=before-getHealth();
        if(!level().isClientSide && loss>0 && getMaxHealth()>0){
            lastHull=getHealth();
            // A fast projectile may already be past the wing by the damage callback.
            var direct=source.getDirectEntity();
            Vec3 at=direct instanceof net.minecraft.world.entity.projectile.Projectile
                ? direct.position() : source.getSourcePosition();
            if(direct!=null && direct.getId()==impactId && impactTick==level().getGameTime()){
                at=impactPos;
                impactId=-1;
            }
            if(at!=null && distanceToSqr(at)<16*16){
                var local=transformPosition(new org.joml.Matrix4d(getVehicleTransform(1)).invert(),at.x,at.y,at.z);
                int points=Math.clamp(Math.round(loss*300/getMaxHealth()),1,100);
                int zone=wingLayout().zone(local.x,local.y,local.z,hitMotion.sweep,foldAmount());
                if(zone>=0){
                    long next=WingDamage.hit(wings(),zone,points);
                    entityData.set(WINGS,next);
                    int side=zone/3;
                    int extra=WingDamage.worst(next,side)-(100-AirframeHealth.health(damage(),side));
                    if(extra>0)entityData.set(DAMAGE,AirframeHealth.hit(damage(),side,extra));
                }else{
                    int section=AirframeHealth.section(local.x,local.z);
                    if(section>=AirframeHealth.TAIL)
                        entityData.set(DAMAGE,AirframeHealth.hit(damage(),section,points));
                }
            }
        }
        return applied;
    }

    void breakWings(){
        long state=wings();
        for(int i=0;i<6;i++)state=WingDamage.hit(state,i,i%3==2?100:60);
        entityData.set(WINGS,state);
        entityData.set(DAMAGE,AirframeHealth.hit(AirframeHealth.hit(damage(),0,100),1,100));
    }

    private void repairModules(){
        float hp=getHealth();
        if(hp>=getMaxHealth() && getMaxHealth()>0){
            if(damage()!=0)entityData.set(DAMAGE,0);
            if(wings()!=0)entityData.set(WINGS,0L);
            repairCredit=0;
        }else if(lastHull>=0 && hp>lastHull && getMaxHealth()>0){
            repairCredit+=(hp-lastHull)*300/getMaxHealth();
            int amount=(int)repairCredit;
            repairCredit-=amount;
            if(amount>0){
                entityData.set(DAMAGE,AirframeHealth.repair(damage(),amount));
                entityData.set(WINGS,WingDamage.repair(wings(),amount));
            }
        }
        lastHull=hp;
    }

    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        super.addAdditionalSaveData(tag);
        tag.putInt("FlightBlocksDamage",damage());
        tag.putLong("FlightBlocksWings",wings());
    }
    @Override protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        super.readAdditionalSaveData(tag);
        entityData.set(DAMAGE,tag.getInt("FlightBlocksDamage"));
        entityData.set(WINGS,tag.getLong("FlightBlocksWings"));
        lastHull=getHealth();
    }

    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);
        builder.define(STRESS,0);
        builder.define(FOLD,false);
        builder.define(DAMAGE,0);
        builder.define(WINGS,0L);
        builder.define(TRICK,false);
        builder.define(ATTITUDE,new Vector3f());
        builder.define(VELOCITY,new Vector3f());
        builder.define(WAYPOINT,java.util.Optional.empty());
    }
    boolean isSu24(){return getType()==FlightBlocks.FENCER.get() || getType()==FlightBlocks.FENCER_UA.get();}
    boolean isSu30(){return getType()==FlightBlocks.FLANKER_30.get();}
    boolean isSu34(){return getType()==FlightBlocks.FULLBACK.get();}
    boolean flanker(){return isSu34() || isSu30() || getType()==FlightBlocks.FLANKER.get();}
    java.util.List<String> stores(){return Hangar.stores(isMig()?"mig_29":isSu24()?"su_24m":"su_33");}
    boolean isMig(){return getType()==FlightBlocks.MIG.get() || getType()==FlightBlocks.MIG_UA.get();}
    boolean stormSelected(Player player){return isSu24() && "Storm".equals(getGunName(getSeatIndex(player)));}
    private net.minecraft.world.entity.Entity mapContact;
    private UUID selectedBy;
    void selectContact(net.minecraft.world.entity.Entity e){
        mapContact = MapContact.enemy(this, e) && distanceToSqr(e) <= (double) FlightScale.STORES * FlightScale.STORES ? e : null;
        selectedBy=mapContact==null?null:getFirstPassenger().getUUID();
    }
    net.minecraft.world.entity.Entity mapContact(){
        if(mapContact!=null && (getFirstPassenger()==null || !getFirstPassenger().getUUID().equals(selectedBy)
                || !MapContact.enemy(this,mapContact)))selectContact(null);
        return mapContact;
    }
    boolean selectedTarget(ServerPlayer player, net.minecraft.world.entity.Entity target) {
        if (mapContact != target || !player.getUUID().equals(selectedBy)) return false;
        selectContact(null);
        return true;
    }

    private int nextRangeNotice;

    void reportLaunchIssue(ServerPlayer player, Component notice) {
        if (tickCount >= nextRangeNotice) {
            nextRangeNotice = tickCount + 20;
            player.displayClientMessage(notice, true);
        }
    }

    boolean folded(){return entityData.get(FOLD);}
    boolean canFold(){
        return getType()==FlightBlocks.FLANKER.get() && onGround() && !isWreck()
            && getSynchedGearRot()<.05f && getDeltaMovement().horizontalDistance()<.04;
    }
    void toggleFold(){if(canFold())entityData.set(FOLD,!folded());}
    private final FlightHandling handling=new FlightHandling();
    private boolean steering;
    private int lastPilot=-1;

    @Override public float getMouseMoveSpeedX(){
        return blackout()?0:steering?handling.x:super.getMouseMoveSpeedX();
    }
    @Override public float getMouseMoveSpeedY(){
        return blackout()?0:steering?handling.y:super.getMouseMoveSpeedY();
    }

    @Override public void setPower(float power){
        // SBW normally applies reverse thrust on the ground while S is held.
        super.setPower(Math.max(0, power));
    }

    @Override public void travel(){
        // Let SBW process fuel, sounds, braking and damage. Never restore power
        // after a shutdown, loss of control or a change of pilot.
        float before=getPower();
        int cost=getEngineInfo() instanceof EngineInfo.Aircraft engine
                ? (int)(engine.getEnergyCostRate()*Math.abs(before)) : 0;
        var pilot=getFirstPassenger();
        boolean manual=pilot instanceof Player && getSeatIndex(pilot)==0
                && (!level().isClientSide || isControlledByLocalInstance())
                && !isWreck() && !getLoiterActive() && !isInFluidType()
                && getHealth()>.1f*getMaxHealth() && !downInputDown()
                && !getMainEngineDamaged() && !getSubEngineDamaged() && getEnergy()>cost;
        if(!level().isClientSide && maneuver!=null && maneuver.done)stopTrick();
        if(entityData.get(TRICK)){
            Vec3 incoming=getDeltaMovement();
            handling.reset();
            steering=true;
            try {super.travel();} finally {steering=false;}
            flyTrick(incoming, getPower());
        }else travelWithHandling();
        if (manual && pilot==getFirstPassenger() && getEnergy()>0 && !isWreck()
                && !getMainEngineDamaged() && !getSubEngineDamaged()
                && (before>0 || forwardInputDown() || backInputDown())) {
            float next=throttleControl.update(before,forwardInputDown() && !overheated() && !blackout(),
                    backInputDown() && !blackout(),sprintInputDown(),pilot.getId());
            if (overheated() && !blackout() && forwardInputDown() && !backInputDown() && before<1)
                next=Throttle.step(before,true,false,false);
            if (next!=getPower()) setPower(next);
        } else {
            throttleControl.reset();
            if (!level().isClientSide && getPower()>1f) setPower(1f);
        }
    }

    private void travelWithHandling(){
        if(!(getFirstPassenger() instanceof Player pilot) || onGround() || isWreck()
                || isInFluidType() || getLoiterActive() || getHealth()<=.1f*getMaxHealth()){
            handling.reset();
            loads.reset();lastPilot=-1;
            super.travel();
            return;
        }
        if(lastPilot!=pilot.getId()){handling.reset();loads.reset();}
        lastPilot=pilot.getId();
        float bias=WingDamage.pull(wings())*Math.clamp((float)getDeltaMovement().length(),0f,1f);
        Vec3 incoming=getDeltaMovement();
        float rollControl=(WingDamage.control(wings(),0)+WingDamage.control(wings(),1))*.5f;
        float pitchControl=Math.min(1,AirframeHealth.health(damage(),AirframeHealth.TAIL)/45f);
        float flow=blackout()?0:1-.65f*loads.stall;
        handling.update(AirframeHealth.authority(damage(),super.getMouseMoveSpeedX())*rollControl*flow+bias,
                super.getMouseMoveSpeedY()*pitchControl*flow,
                (float)getDeltaMovement().length(),getRoll(),getXRot(),profile());
        steering=true;
        try {
            super.travel();
        } finally {
            steering=false;
        }
        if(!onGround() && !isWreck()){
            Vec3 v=getDeltaMovement();
            float wing=(WingDamage.missing(wings(),1)?1:0)-(WingDamage.missing(wings(),0)?1:0);
            float engine=((getSubEngineDamaged()?1:0)-(getMainEngineDamaged()?1:0))*Math.clamp(getPower(),0f,1f);
            double gravity=computed().getGravity();
            double minSpeed=(isSu24()?.58:isSu34()?.54:isMig()?.42:.48)*(getSynchedGearRot()<.5f?.65:1);
            // Include horizontal acceleration in banked turns. One G at level cruise.
            Vec3 acceleration=v.subtract(incoming).add(0,gravity,0);
            Vec3 normal=acceleration.subtract(v.normalize().scale(acceleration.dot(v.normalize())));
            double load=Math.copySign(normal.length(),acceleration.y);
            loads.update(v.length(),v.normalize().dot(getLookAngle()),load-gravity,gravity,
                    getRoll(),wing+engine*.3f,minSpeed);
            float pressure=Math.clamp((float)v.length(),0,1);
            setYRot(getYRot()+handling.turn*pitchControl+.45f*engine+2.4f*loads.spin);
            setRoll(getRoll()+wing*pressure*2.7f+loads.spin*3);
            float drop=loads.stall+(tailGone()?.45f:0);
            setXRot(Math.clamp(getXRot()+drop*1.2f,-90f,90f));
            double loss=loads.drag+.01*Math.abs(wing);
            setDeltaMovement(v.scale(handling.retention*(1-loss)).add(0,-gravity*(drop+.5*Math.abs(wing)),0));
        }
    }

    @Override public void tick(){
        super.tick();
        if(!level().isClientSide){
            var pilot=getFirstPassenger();
            int id=pilot instanceof Player && getSeatIndex(pilot)==0?pilot.getId():-1;
            entityData.set(STRESS,stress.tick(id,!onGround() && !isWreck() && !isInFluidType(),loads.g,getPower()));
            if((overheated() || blackout()) && getPower()>1)setPower(1);
            repairModules();
            if(!isVehicle() && waypoint()!=null)waypoint(null);
        }
        if(!level().isClientSide && mapContact!=null)mapContact();
        if(!level().isClientSide && folded() && !canFold())entityData.set(FOLD,false);
    }

    private static final int STORM_MIN_CLEARANCE = 80;
    private int nextAltitudeNotice;

    private boolean blocked(LivingEntity shooter, String weapon, Vec3 target) {
        if (level().isClientSide || !isSu24() || !"Storm".equals(weapon)) {
            return false;
        }
        if (target==null) {
            if (shooter instanceof ServerPlayer player && tickCount >= nextAltitudeNotice) {
                nextAltitudeNotice=tickCount+20;
                player.displayClientMessage(Component.translatable("flightblocks.storm.bad_xyz"),true);
            }
            return true;
        }
        Vec3 start = position();
        var surface = level().clip(new ClipContext(start, start.add(0, -STORM_MIN_CLEARANCE, 0),
            ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        if (!onGround() && (surface.getType() == HitResult.Type.MISS
                || start.y - surface.getLocation().y >= STORM_MIN_CLEARANCE)) {
            return false;
        }
        if (shooter instanceof ServerPlayer player && tickCount >= nextAltitudeNotice) {
            nextAltitudeNotice = tickCount + 20;
            player.displayClientMessage(Component.translatable("flightblocks.storm.too_low", STORM_MIN_CLEARANCE), true);
        }
        return true;
    }

    @Override public void vehicleShoot(LivingEntity shooter, String weapon, Vec3 target) {
        if (!blocked(shooter, weapon, target))
            super.vehicleShoot(shooter, weapon, target);
    }

    @Override public void vehicleShoot(LivingEntity shooter, String weapon, UUID lock, Vec3 target) {
        if (!blocked(shooter, weapon, target))
            super.vehicleShoot(shooter, weapon, "Storm".equals(weapon) ? null : lock, target);
    }

    @Override public void vehicleShoot(LivingEntity shooter, UUID lock, Vec3 target) {
        String weapon=getGunName(getSeatIndex(shooter));
        if (!blocked(shooter, weapon, target))
            super.vehicleShoot(shooter, "Storm".equals(weapon) ? null : lock, target);
    }

    private final FlightMotion hitMotion=new FlightMotion();
    private Vec3[] rest;
    private float oldSweep,foldTravel;
    private int foldTick=-1;
    float foldAmount(){return FlightMotion.ease((foldTravel-.1f)/.9f);}
    float sweep(float partial){return oldSweep+(hitMotion.sweep-oldSweep)*partial;}

    @Override public void updateOBB(){
        var boxes=getObb();
        int n=boxes.size();
        boolean folding=isSu24();
        if(hitMotion!=null && n==(flanker()?29:27)){
            if(rest==null){
                rest=new Vec3[n];
                for(int i=0;i<n;i++)rest[i]=boxes.get(i).getPosition();
            }
            oldSweep=hitMotion.sweep;
            hitMotion.update(tickCount,onGround(),isWreck(),getSynchedGearRot(),(float)getDeltaMovement().length(),getPower());
            if(folding){
                for(int i=n-9;i<n-3;i++){
                    var b=boxes.get(i);
                    Vec3 v=rest[i];
                    double sign=Math.signum(v.x);
                    float angle=(float)(sign*.49*hitMotion.sweep);
                    Vec3 pivot=new Vec3(sign*2.56,v.y,-23.0/16);
                    b.setPosition(v.subtract(pivot).yRot(angle).add(pivot));
                    b.setCustomRotate(new Vec3(0,Math.toDegrees(angle),0));
                }
            }
            if(foldTick!=tickCount){
                foldTick=tickCount;
                foldTravel=Math.clamp(foldTravel+(folded()?1f:-1f)/38f,0f,1f);
            }
            // Shorten the preceding box too if it straddles the fracture line.
            for(int i=n-7;i<n-5;i++){
                var box=boxes.get(i);
                Vec3 size=box.getSize(),center=rest[i];
                int side=center.x>0?0:1;
                double overlap=Math.max(0,Math.abs(center.x)+size.x-wingLayout().cut);
                if(overlap==0)continue;
                double trim=WingDamage.broken(wings(),side)?overlap*.5:0;
                box.setPosition(center.add(-Math.signum(center.x)*trim,0,0));
                box.getOBB().setExtents(new org.joml.Vector3d(size.x-trim,size.y,size.z));
            }
            // Restore the original extents on repair, including boxes not trimmed above.
            for(int i=n-9;i<n-5;i++){
                var box=boxes.get(i);
                Vec3 size=box.getSize();
                boolean missing=WingDamage.missing(wings(),rest[i].x>0?0:1);
                if(missing || i<n-7 || Math.abs(rest[i].x)+size.x<=wingLayout().cut)
                    box.getOBB().setExtents(new org.joml.Vector3d(size.x,size.y,size.z).mul(missing?0:1));
            }
            // The final pair of wing boxes precedes the three wheel boxes.
            for(int i=n-5;i<n-3;i++){
                var box=boxes.get(i);
                Vec3 size=box.getSize(),center=rest[i];
                int side=center.x>0?0:1;
                double scale=WingDamage.broken(wings(),side)||WingDamage.missing(wings(),side)?0:1;
                box.getOBB().setExtents(new org.joml.Vector3d(size.x,size.y,size.z).mul(scale));
                if(wingLayout()==WingDamage.FLANKER){
                    double angle=foldAmount()*Math.PI/2;
                    double radius=Math.abs(center.x)-WingDamage.FLANKER.cut;
                    box.setPosition(center.add(Math.signum(center.x)*radius*(Math.cos(angle)-1),radius*Math.sin(angle),0));
                    box.setCustomRotate(new Vec3(0,0,Math.signum(center.x)*Math.toDegrees(angle)));
                }
            }
            for(int i=n-3;i<n;i++){
                var b=boxes.get(i);
                Vec3 size=b.getSize(),p=rest[i];
                float t=FlightMotion.ease(hitMotion.gear);
                b.setPosition(p.add(0,size.y*t,0));
                b.getOBB().setExtents(new org.joml.Vector3d(size.x*(1-t),size.y*(1-t),size.z*(1-t)));
            }
        }
        super.updateOBB();
    }

    @OnlyIn(Dist.CLIENT) private PlaneView view;

    @OnlyIn(Dist.CLIENT)
    PlaneView view() {
        if (view == null) view = new PlaneView();
        return view;
    }

    @Override @OnlyIn(Dist.CLIENT)
    public Vec3 getCameraPosition(float partial, Player player, boolean zoom, boolean firstPerson) {
        if (FlightMap.tracking(this)) return FlightMap.camera(partial);
        if (!firstPerson) return view().orbit(this, partial, player);
        if (!zoom && isSu34()) {
            var eye = PlaneView.cockpitEye(this);
            int seat = getSeatIndex(player);
            if (eye != null && (seat == 0 || seat == 1)) {
                var point = transformPosition(getVehicleTransform(partial),
                        seat == 0 ? -eye.pivotX() : eye.pivotX(), eye.pivotY(), -eye.pivotZ());
                return new Vec3(point.x, point.y, point.z);
            }
        }
        return super.getCameraPosition(partial, player, zoom, true);
    }

    @Override @OnlyIn(Dist.CLIENT)
    public Vec2 getCameraRotation(float partial, Player player, boolean zoom, boolean firstPerson) {
        if (FlightMap.tracking(this)) return FlightMap.rotation(partial);
        if (firstPerson && (zoom || com.atsuishio.superbwarfare.event.ClientEventHandler.isNacelleCam(player)))
            return super.getCameraRotation(partial, player, zoom, true);
        return view().angles(this, partial, player, firstPerson);
    }
}
