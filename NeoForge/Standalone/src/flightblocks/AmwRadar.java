package flightblocks;

import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import ru.player.cruisemissiles.compat.CompatConfig;
import ru.player.cruisemissiles.entity.SamMissileChunkKeeper;

public final class AmwRadar {
    private AmwRadar() {}

    // Keep AMW's explicit IFF, including friendly tags. Classify only unknown aircraft.
    public static byte teamContact(net.minecraft.world.entity.Entity station,net.minecraft.world.entity.Entity target){
        if(!(target instanceof Jet jet) || !(station instanceof ru.player.cruisemissiles.entity.BukFireStationEntity
                || station instanceof ru.player.cruisemissiles.entity.BukRadarEntity))return 0;
        var operator=station.getFirstPassenger();
        var pilot=jet.getFirstPassenger();
        var side=operator!=null && operator.getTeam()!=null?operator.getTeam():station.getTeam();
        var other=pilot!=null && pilot.getTeam()!=null?pilot.getTeam():jet.getTeam();
        if(side!=null && other!=null){
            if(side.isAlliedTo(other))return 1;
            if(operator instanceof net.minecraft.server.level.ServerPlayer player
                    && pilot instanceof net.minecraft.world.entity.player.Player enemy
                    && (!player.server.isPvpAllowed() || !player.canHarmPlayer(enemy)))return 0;
            return 2;
        }
        return jet.bot!=null?(byte)2:0;
    }

    private static final ThreadLocal<Set<UUID>> BURST=new ThreadLocal<>();

    public static void burst(Runnable action){
        var parent=BURST.get();
        BURST.set(new HashSet<>());
        try{action.run();}
        finally{
            if(parent==null)BURST.remove();
            else BURST.set(parent);
        }
    }

    static void damaged(Jet jet){
        var hit=BURST.get();
        if(hit!=null)hit.add(jet.getUUID());
    }

    public static void excludeDamaged(Set<UUID> seen){
        var hit=BURST.get();
        if(hit!=null)seen.addAll(hit);
    }

    public static void recordBurst(Entity round,Entity target,boolean direct){
        if(round instanceof Missile missile && target instanceof Jet jet)
            missile.recordBurst(jet,direct);
    }

    public static boolean interceptor(Entity entity) {
        return entity instanceof Missile;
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
        return entity instanceof Missile missile && missile.isDetachedFlight()
            && missile.level() == level && missile.isAlive() && !missile.isRemoved();
    }
}
