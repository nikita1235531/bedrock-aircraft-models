package flightblocks;

import com.atsuishio.superbwarfare.api.event.ProjectileHitEvent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import ru.player.cruisemissiles.entity.MissileEntity;

@EventBusSubscriber(modid="flightblocks")
public final class ArcadeIntercepts {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHit(ProjectileHitEvent.HitEntity hit) {
        if (!(hit.getProjectile() instanceof ArcadeInterceptor shot) ||
            !(shot.level() instanceof ServerLevel level) ||
            !(hit.getTarget() instanceof MissileEntity target) ||
            shot.isRemoved() || !target.isAlive() || target.isRemoved()) return;

        hit.setCanceled(true);
        var point = hit.getHitVec();
        target.discard();
        shot.setExplosionRadius(0);
        shot.discard();
        level.sendParticles(ParticleTypes.POOF, point.x, point.y, point.z, 7, .23, .23, .23, .04);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y, point.z, 12, .2, .2, .2, .12);
        level.playSound(null, point.x, point.y, point.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, .85f, 1.15f);
        if (hit.getOwner() instanceof ServerPlayer player) {
            player.displayClientMessage(Component.translatable("flightblocks.intercept.confirmed"), true);
        }
    }
}
