package flightblocks;

import java.util.UUID;
import net.minecraft.world.entity.Entity;
import ru.player.cruisemissiles.entity.MissileEntity;

/** A map icon requires positive carrier attribution. Unmarked AMW entities stay neutral. */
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
        if (contact instanceof AmwInterceptor flight) {
            return plane.level() == flight.level() && flight.foreignTo(plane);
        }
        if(!(contact instanceof MissileEntity missile) || !available(missile.isAlive(),missile.isRemoved(),
                missile.isSamDisabled(),plane.level()==contact.level()))return false;
        var pilot=plane.getFirstPassenger();
        String marker=StormEntity.marker(contact);
        if(pilot==null || !foreign(marker,plane.getUUID(),pilot.getUUID()))return false;
        UUID owner=UUID.fromString(marker.split("/")[2]);
        var player=plane.level().getPlayerByUUID(owner);
        if(player!=null)return player.getRootVehicle()!=plane && !pilot.isAlliedTo(player);
        // The pilot may be outside the client's entity range. The server still checks the team.
        return plane.level().isClientSide && pilot.getTeam()==null;
    }
}
