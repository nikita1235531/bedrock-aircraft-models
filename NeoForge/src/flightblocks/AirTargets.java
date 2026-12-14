package flightblocks;

import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.entity.projectile.MissileProjectile;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import ru.player.cruisemissiles.entity.Buk9M317MissileEntity;
import ru.player.cruisemissiles.entity.MissileEntity;

public final class AirTargets {
    private AirTargets() {}

    public static boolean restricted(Player player) {
        if (!(player.getVehicle() instanceof FlightPlane plane)) return false;
        String weapon = plane.getGunName(plane.getSeatIndex(player));
        return "r27".equals(weapon) || "r73".equals(weapon);
    }

    public static boolean eligible(Player player, Entity entity) {
        if ((entity instanceof AmwInterceptor || entity instanceof MissileEntity)
                && player.getVehicle() instanceof FlightPlane plane) {
            return MapContact.enemy(plane, entity);
        }
        return eligible(entity);
    }

    static boolean eligible(Entity entity) {
        if (entity == null || !entity.isAlive() || entity.isRemoved()) return false;
        if (entity instanceof VehicleEntity vehicle) {
            return vehicle.getVehicleType() == VehicleType.AIRPLANE && !vehicle.isWreck();
        }
        if (entity instanceof MissileEntity missile) return !missile.isSamDisabled();
        return entity instanceof Buk9M317MissileEntity || entity instanceof MissileProjectile
            && !(entity instanceof StoreRelease);
    }
}
