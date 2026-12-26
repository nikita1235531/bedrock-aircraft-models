package flightblocks.mixin;

import flightblocks.AmwRadar;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.player.cruisemissiles.entity.Buk9M317MissileEntity;

@Mixin(value=Buk9M317MissileEntity.class,remap=false)
abstract class BukRoundMixin {
    @Unique private boolean flightblocks$spent;

    @Inject(method="detonate(Lnet/minecraft/world/entity/Entity;Z)V",at=@At("HEAD"),cancellable=true,require=1)
    private void flightblocks$once(Entity target,boolean direct,CallbackInfo ci){
        Entity e=(Entity)(Object)this;
        if(e.level().isClientSide)return;
        if(AmwRadar.interceptor(e)){
            AmwRadar.recordBurst(e,target,direct);
            return;
        }
        if(e.isRemoved() || flightblocks$spent)ci.cancel();
        else flightblocks$spent=true;
    }

    @Inject(method="advanceClientVisual",at=@At("TAIL"),require=1)
    private void flightblocks$trace(CallbackInfo ci){
        var m=(Buk9M317MissileEntity)(Object)this;
        if(!m.level().isClientSide || AmwRadar.interceptor(m) || m.isRemoved() || !m.hasClearedTube()
            || m.tickCount>40 || m.tickCount%2!=0 || m.getLauncherEntityId()<0)return;
        // A brief, local tracer after the tube clears. No duplicate projectile or long-lived emitter.
        if(m.level().getNearestPlayer(m,128)==null)return;
        var p=m.position().subtract(m.getDeltaMovement().normalize().scale(1.2));
        m.level().addParticle(ParticleTypes.END_ROD,p.x,p.y,p.z,0,0,0);
    }
}
