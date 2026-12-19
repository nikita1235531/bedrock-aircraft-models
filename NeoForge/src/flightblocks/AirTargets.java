package flightblocks;

import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.atsuishio.superbwarfare.data.gun.ShootParameters;
import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
        return requiresLock(weapon);
    }

    static boolean requiresLock(String weapon){
        return "r60".equals(weapon) || "r77".equals(weapon) || "r27".equals(weapon) || "r73".equals(weapon);
    }

    public static boolean eligible(Player player, Entity entity) {
        if ((entity instanceof AmwInterceptor || entity instanceof MissileEntity)
                && player.getVehicle() instanceof FlightPlane plane) {
            return MapContact.enemy(plane, entity);
        }
        return eligible(entity);
    }

    public static ShootParameters prepareLaunch(ShootParameters shot) {
        if (shot.shooter == null || !(shot.shooter.getRootVehicle() instanceof FlightPlane plane)) return shot;
        String name = shot.data.get(GunProp.NAME);
        boolean shortRange = "weapon.flightblocks.r27".equals(name) || "weapon.flightblocks.r60".equals(name);
        if (!shortRange && !"weapon.flightblocks.r77".equals(name) && !"weapon.flightblocks.r73".equals(name)) return shot;

        Entity target = plane.mapContact();
        if (target == null && shot.targetEntityUUID != null) {
            target = MapContact.resolve(shot.level, shot.targetEntityUUID);
        }
        if (!canGuide(plane, shot.shooter, target)) {
            if (shot.shooter instanceof ServerPlayer player) {
                plane.reportLaunchIssue(player, Component.translatable("flightblocks.air.no_lock",
                    Component.translatable(name)));
            }
            return null;
        }
        int range = FlightScale.limit(shortRange);
        double distanceSquared = shot.shootPosition.distanceToSqr(target.position());
        if (distanceSquared > (double) range * range) {
            if (shot.shooter instanceof ServerPlayer player) {
                plane.reportLaunchIssue(player, Component.translatable("flightblocks.air.out_of_range",
                    Component.translatable(name), (int) Math.ceil(Math.sqrt(distanceSquared)), range));
            }
            return null;
        }
        return shot.copy(shot.ammoSupplier, shot.shooter, shot.level, shot.shootPosition,
            shot.shootDirection, shot.data, shot.spread, shot.zoom, target.getUUID(), null);
    }

    public static void bindLaunchTarget(Entity projectile, ShootParameters shot) {
        if (projectile instanceof StoreRelease release && shot.targetEntityUUID != null) {
            // SBW's entity lookup only sees loaded targets. Preserve the approved UUID here.
            release.setTargetUuid(shot.targetEntityUUID.toString());
        }
    }

    static boolean canGuide(FlightPlane carrier, Entity shooter, Entity target) {
        if (!eligible(target) || target == carrier || target == shooter
                || shooter != null && shooter.isPassengerOfSameVehicle(target)) return false;
        if (target instanceof MissileEntity || target instanceof AmwInterceptor) {
            return carrier != null && MapContact.enemy(carrier, target);
        }
        return true;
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
