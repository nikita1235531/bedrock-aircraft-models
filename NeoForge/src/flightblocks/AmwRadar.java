package flightblocks;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import ru.player.cruisemissiles.compat.CompatConfig;
import ru.player.cruisemissiles.compat.ExternalTargets;
import ru.player.cruisemissiles.entity.SamMissileChunkKeeper;
import ru.player.cruisemissiles.radar.BukRadarContact;

public final class AmwRadar {
    private AmwRadar() {}

    public static boolean interceptor(Entity entity) {
        return entity instanceof AmwInterceptor;
    }

    public static byte affiliation(Entity radar, Entity entity, byte original) {
        if (!(entity instanceof AmwInterceptor missile) || original != BukRadarContact.IFF_UNKNOWN) {
            return original;
        }
        var pilot = missile.radarPilot();
        if (pilot != null && ExternalTargets.iff(radar, pilot) == BukRadarContact.IFF_FRIEND) {
            return BukRadarContact.IFF_FRIEND;
        }
        return BukRadarContact.IFF_FOE;
    }

    public static List<Entity> includeDetached(ServerLevel level, List<Entity> loaded) {
        if (!CompatConfig.enabled()) return loaded;
        List<Entity> combined = null;
        for (var missile : SamMissileChunkKeeper.activeMissiles()) {
            if (!detached(level, missile) || loaded.contains(missile)) continue;
            if (combined == null) combined = new ArrayList<>(loaded);
            combined.add(missile);
        }
        return combined == null ? loaded : combined;
    }

    public static Entity detachedById(ServerLevel level, int id) {
        return findDetached(level, missile -> missile.getId() == id);
    }

    public static Entity detachedByUuid(ServerLevel level, UUID uuid) {
        return findDetached(level, missile -> missile.getUUID().equals(uuid));
    }

    private static Entity findDetached(ServerLevel level, Predicate<Entity> matches) {
        if (!CompatConfig.enabled()) return null;
        for (var missile : SamMissileChunkKeeper.activeMissiles()) {
            if (detached(level, missile) && matches.test(missile)) return missile;
        }
        return null;
    }

    private static boolean detached(ServerLevel level, Entity entity) {
        return entity instanceof AmwInterceptor missile && missile.isDetachedFlight()
            && missile.level() == level && missile.isAlive() && !missile.isRemoved();
    }
}
