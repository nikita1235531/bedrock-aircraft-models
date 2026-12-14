package flightblocks;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

@EventBusSubscriber(modid = "flightblocks")
public final class TargetNotices {
    private static final Map<Entity, Map<UUID, Long>> WATCHERS = new WeakHashMap<>();

    private TargetNotices() {}

    static void watch(Entity target, ServerPlayer player) {
        WATCHERS.computeIfAbsent(target, key -> new HashMap<>())
            .put(player.getUUID(), player.serverLevel().getGameTime() + 3600);
    }

    public static void destroyed(Entity target) {
        if (!(target.level() instanceof ServerLevel level)) return;
        Map<UUID, Long> launched = WATCHERS.remove(target);
        long now = level.getGameTime();
        for (ServerPlayer player : level.players()) {
            boolean watching = launched != null && launched.getOrDefault(player.getUUID(), -1L) >= now;
            if (player.getVehicle() instanceof FlightPlane plane) {
                watching |= plane.selectedTarget(player, target);
            }
            if (watching) {
                player.displayClientMessage(Component.translatable("flightblocks.air.target_destroyed",
                    target.getName()), true);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getEntity().getRemovalReason() == Entity.RemovalReason.KILLED) {
            destroyed(event.getEntity());
        }
    }
}
