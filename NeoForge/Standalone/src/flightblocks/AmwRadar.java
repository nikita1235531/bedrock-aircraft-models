package flightblocks;

import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.entity.Entity;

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

    /** A Buk warhead that reaches one of our rounds destroys it. */
    public static void intercept(Entity target){
        if(target instanceof Missile round&&round.isAlive())round.shootDown();
    }

    public static boolean round(Entity entity){return entity instanceof Missile;}
}
