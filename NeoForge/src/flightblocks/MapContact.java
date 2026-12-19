package flightblocks;

import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import ru.player.cruisemissiles.compat.ExternalTargets;
import ru.player.cruisemissiles.entity.MissileChunkKeeper;
import ru.player.cruisemissiles.entity.MissileEntity;

/** Air contacts shared by the cockpit, map and release. */
final class MapContact {
    static boolean foreign(String marker, UUID plane, UUID pilot) {
        if(marker==null)return false;
        String[] parts=marker.split("/");
        if(parts.length!=4 || !"flightblocks".equals(parts[0]))return false;
        try {
            return !plane.equals(UUID.fromString(parts[1])) && !pilot.equals(UUID.fromString(parts[2]));
        } catch(IllegalArgumentException ex){return false;}
    }

    static boolean available(boolean alive,boolean removed,boolean disabled,boolean sameWorld){
        return alive && !removed && !disabled && sameWorld;
    }

    static boolean enemy(FlightPlane plane, Entity contact) {
        if(contact instanceof com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity aircraft){
            var pilot=plane.getFirstPassenger();
            if(pilot==null || contact==plane || contact.level()!=plane.level() || !AirTargets.eligible(contact)
                    || aircraft.onGround() || aircraft.isPassengerOfSameVehicle(plane)
                    || pilot.isAlliedTo(aircraft) || plane.isAlliedTo(aircraft)
                    || pilot instanceof net.minecraft.world.entity.player.Player p && aircraft.isInvisibleTo(p))return false;
            for(var rider:aircraft.getPassengers())if(rider==pilot || pilot.isAlliedTo(rider))return false;
            return FlightScale.visible(0,contact.getX()-plane.getX(),contact.getZ()-plane.getZ());
        }
        if (contact instanceof AmwInterceptor flight) {
            return plane.level() == flight.level() && flight.foreignTo(plane);
        }
        if(!(contact instanceof MissileEntity missile) || !available(missile.isAlive(),missile.isRemoved(),
                missile.isSamDisabled(),plane.level()==contact.level()))return false;
        var pilot=plane.getFirstPassenger();
        String marker=StormEntity.marker(contact);
        if (pilot == null) return false;
        // Match native AMW radar contacts while retaining carrier attribution for Flight Blocks launches.
        if (marker == null) return !missile.getTags().contains("cruisemissiles:iff_friend");
        if (!foreign(marker, plane.getUUID(), pilot.getUUID())) return false;
        UUID owner=UUID.fromString(marker.split("/")[2]);
        var player=plane.level().getPlayerByUUID(owner);
        if(player!=null)return player.getRootVehicle()!=plane && !pilot.isAlliedTo(player);
        // The pilot may be outside the client's entity range. The server still checks the team.
        return plane.level().isClientSide && pilot.getTeam()==null;
    }

    static Entity resolve(ServerLevel level, int id) {
        Entity entity = level.getEntity(id);
        if (entity == null) entity = ExternalTargets.resolve(level, id);
        return entity == null ? AmwRadar.detachedById(level, id) : entity;
    }

    static Entity resolve(ServerLevel level, UUID id) {
        Entity entity = level.getEntity(id);
        if (entity != null) return entity;
        for (MissileEntity missile : MissileChunkKeeper.activeMissiles()) {
            if (missile.level() == level && missile.getUUID().equals(id) && missile.isAlive()
                    && !missile.isRemoved() && !missile.isSamDisabled()) return missile;
        }
        return AmwRadar.detachedByUuid(level, id);
    }

}
