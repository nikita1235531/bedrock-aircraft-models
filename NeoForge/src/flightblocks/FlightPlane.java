package flightblocks;

import java.util.UUID;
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

final class FlightPlane extends A10Entity {
    FlightPlane(EntityType<A10Entity> type, Level level) {
        super(type, level);
    }

    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> FOLD =
        net.minecraft.network.syncher.SynchedEntityData.defineId(FlightPlane.class,net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);
        builder.define(FOLD,false);
    }
    boolean isSu24(){return getType()==FlightBlocks.FENCER.get() || getType()==FlightBlocks.FENCER_UA.get();}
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
        return steering?handling.x:super.getMouseMoveSpeedX();
    }
    @Override public float getMouseMoveSpeedY(){
        return steering?handling.y:super.getMouseMoveSpeedY();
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
        travelWithHandling();
        if (manual && pilot==getFirstPassenger() && getEnergy()>0 && !isWreck()
                && !getMainEngineDamaged() && !getSubEngineDamaged()
                && (before>0 || forwardInputDown() || backInputDown())) {
            float next=Throttle.step(before,forwardInputDown(),backInputDown(),sprintInputDown());
            if (next!=getPower()) setPower(next);
        }
    }

    private void travelWithHandling(){
        if(!(getFirstPassenger() instanceof Player pilot) || onGround() || isWreck()
                || isInFluidType() || getLoiterActive() || getHealth()<=.1f*getMaxHealth()){
            handling.reset();
            lastPilot=-1;
            super.travel();
            return;
        }
        if(lastPilot!=pilot.getId())handling.reset();
        lastPilot=pilot.getId();
        handling.update(super.getMouseMoveSpeedX(),super.getMouseMoveSpeedY(),
                (float)getDeltaMovement().length(),getRoll(),getXRot());
        steering=true;
        try {
            super.travel();
        } finally {
            steering=false;
        }
        if(!onGround() && !isWreck()){
            if(handling.turn!=0)setYRot(getYRot()+handling.turn);
            if(handling.retention<1)setDeltaMovement(getDeltaMovement().scale(handling.retention));
        }
    }

    @Override public void tick(){
        super.tick();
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
    private float oldSweep;
    float sweep(float partial){return oldSweep+(hitMotion.sweep-oldSweep)*partial;}

    @Override public void updateOBB(){
        var boxes=getObb();
        int n=boxes.size();
        boolean folding=isSu24();
        if(hitMotion!=null && n==(getType()==FlightBlocks.FLANKER.get()?29:27)){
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
