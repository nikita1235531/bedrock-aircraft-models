package flightblocks.mixin;

import flightblocks.AmwAnimation;
import flightblocks.StormMotion;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.player.cruisemissiles.missile.MountedReleaseFlight;

/** Use AMW's own tracking and animation packets, including its world collision checks. */
@Pseudo
@Mixin(targets="ru.player.cruisemissiles.entity.MissileEntity", remap=false)
abstract class AmwAnimationMixin implements AmwAnimation {
    @Unique private static final EntityDataAccessor<Integer> flightblocks$animation =
        SynchedEntityData.defineId(ru.player.cruisemissiles.entity.MissileEntity.class, EntityDataSerializers.INT);
    @Unique private static final EntityDataAccessor<Float> flightblocks$releaseY =
        SynchedEntityData.defineId(ru.player.cruisemissiles.entity.MissileEntity.class, EntityDataSerializers.FLOAT);
    @Unique private static final EntityDataAccessor<String> flightblocks$storeId =
        SynchedEntityData.defineId(ru.player.cruisemissiles.entity.MissileEntity.class, EntityDataSerializers.STRING);
    @Override public String flightblocks$store(){
        return ((Entity)(Object)this).getEntityData().get(flightblocks$storeId);
    }
    @Unique private double flightblocks$origin;
    @Unique private int flightblocks$life;

    @Inject(method="drivenFlightTick",at=@At("HEAD"),cancellable=true,require=1)
    private void flightblocks$expiry(CallbackInfo ci){
        Entity missile=(Entity)(Object)this;
        if(flightblocks$frame()>=0&&(++flightblocks$life>1050||missile.getY()<missile.level().getMinBuildHeight())){
            missile.discard();
            ci.cancel();
        }
    }

    @Inject(method="defineSynchedData", at=@At("TAIL"), require=1)
    private void flightblocks$define(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(flightblocks$storeId,"");
        builder.define(flightblocks$animation, -1);
        builder.define(flightblocks$releaseY, Float.NaN);
    }

    @Override public int flightblocks$frame() {
        return ((Entity)(Object)this).getEntityData().get(flightblocks$animation);
    }

    @Override public float flightblocks$releaseHeight() {
        return ((Entity)(Object)this).getEntityData().get(flightblocks$releaseY);
    }

    @Inject(method="initMountedRoute", at=@At("RETURN"), require=1)
    private void flightblocks$begin(CallbackInfo ci) {
        Entity e = (Entity)(Object)this;
        if (e.getTags().stream().anyMatch(k->k.startsWith("flightblocks/")) && "cruisemissiles:missile_storm_shadow".equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString())) {
            e.getEntityData().set(flightblocks$storeId,e.getTags().stream()
                .filter(tag->tag.startsWith("flightblocks_store/"))
                .map(tag->tag.substring("flightblocks_store/".length())).findFirst()
                .orElse(e.getTags().contains("flightblocks_scalp")?"scalp_eg":"storm_shadow"));
            flightblocks$origin = e.getY();
            e.getEntityData().set(flightblocks$releaseY, (float) flightblocks$origin);
            e.getEntityData().set(flightblocks$animation, 0);
        }
    }

    @Redirect(method="drivenFlightTick", at=@At(value="INVOKE",
        target="Lru/player/cruisemissiles/missile/MountedReleaseFlight;step(Lnet/minecraft/world/phys/Vec3;D)Lnet/minecraft/world/phys/Vec3;"), require=1)
    private Vec3 flightblocks$keyframe(MountedReleaseFlight stage, Vec3 current, double speed) {
        int frame = flightblocks$frame();
        if (frame < 0) return stage.step(current, speed);
        Entity e = (Entity)(Object)this;
        int next = Math.min(frame + 1, StormMotion.END_FRAME);
        e.getEntityData().set(flightblocks$animation, next);
        return new Vec3(current.x, flightblocks$origin + StormMotion.offsetY(next) - e.getY(), current.z);
    }

    @Redirect(method="drivenFlightTick", at=@At(value="INVOKE",
        target="Lru/player/cruisemissiles/missile/MountedReleaseFlight;engineActive()Z"), require=1)
    private boolean flightblocks$active(MountedReleaseFlight stage) {
        return flightblocks$frame() < 0 ? stage.engineActive() : flightblocks$reached();
    }

    @Redirect(method="drivenFlightTick", at=@At(value="INVOKE",
        target="Lru/player/cruisemissiles/missile/MountedReleaseFlight;finished()Z"), require=1)
    private boolean flightblocks$finished(MountedReleaseFlight stage) {
        if (flightblocks$frame() < 0) return stage.finished();
        if (!flightblocks$reached()) return false;
        ((Entity)(Object)this).getEntityData().set(flightblocks$animation, StormMotion.END_FRAME + 1);
        return true;
    }

    @Unique private boolean flightblocks$reached() {
        return StormMotion.complete(flightblocks$frame(), flightblocks$origin, ((Entity)(Object)this).getY());
    }
}
