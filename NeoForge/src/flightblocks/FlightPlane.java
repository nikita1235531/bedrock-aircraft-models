package flightblocks;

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
    boolean folded(){return entityData.get(FOLD);}
    boolean canFold(){
        return getType()==FlightBlocks.FLANKER.get() && onGround() && !isWreck()
            && getSynchedGearRot()<.05f && getDeltaMovement().horizontalDistance()<.04;
    }
    void toggleFold(){if(canFold())entityData.set(FOLD,!folded());}
    @Override public void tick(){
        super.tick();
        if(!level().isClientSide && folded() && !canFold())entityData.set(FOLD,false);
    }

    private final FlightMotion hitMotion=new FlightMotion();
    private Vec3[] rest;
    private float oldSweep;
    float sweep(float partial){return oldSweep+(hitMotion.sweep-oldSweep)*partial;}

    @Override public void updateOBB(){
        var boxes=getObb();
        int n=boxes.size();
        boolean folding=getType()==FlightBlocks.FENCER.get();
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

    @Override @OnlyIn(Dist.CLIENT)
    public float getEngineSoundVolume() {
        return super.getEngineSoundVolume() * Atmosphere.engineGain(this);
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
