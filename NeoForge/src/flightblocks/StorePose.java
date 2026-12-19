package flightblocks;

import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Client-only blend from a mounted mesh centre to the animated world pose. */
final class StorePose {
    private static final WeakHashMap<FlightPlane, Vec3[]> mounts = new WeakHashMap<>();
    private static final WeakHashMap<Entity, StorePose> poses = new WeakHashMap<>();
    private final FlightPlane plane;
    private final int index;

    private StorePose(FlightPlane plane, int index) {
        this.plane = plane;
        this.index = index;
    }

    static void remember(FlightPlane plane, int slot, Vector3f pivot) {
        Vec3[] pair = mounts.computeIfAbsent(plane, ignored -> new Vec3[2]);
        pair[slot - 1] = new Vec3(-pivot.x, pivot.y, -pivot.z);
    }

    private static Vec3 anchor(FlightPlane plane, int index, float partial) {
        Vec3[] pair = mounts.get(plane);
        Vec3 local = pair == null ? null : pair[index];
        // The camera can open before the first aircraft render.
        if (local == null) local = new Vec3(index == 0 ? 3.31 : -3.31, 31.029442 / 16, -2.98);
        var point = plane.transformPosition(plane.getVehicleTransform(partial), local.x, local.y, local.z);
        return new Vec3(point.x, point.y, point.z);
    }

    private static StorePose find(Entity entity, float partial) {
        FlightPlane carrier = FlightMap.surrogate(entity) ? FlightMap.cameraSource() : null;
        if (entity instanceof StormEntity storm && storm.getOwner() != null
                && storm.getOwner().getRootVehicle() instanceof FlightPlane owner) carrier = owner;
        if (carrier == null) {
            String marker = StormEntity.marker(entity);
            if (marker == null) return null;
            for (var candidate : entity.level().getEntitiesOfClass(FlightPlane.class, entity.getBoundingBox().inflate(64))) {
                if (marker.startsWith("flightblocks/" + candidate.getUUID() + "/")) {
                    carrier = candidate;
                    break;
                }
            }
        }
        if (carrier == null || !carrier.isSu24()) return null;
        double left = anchor(carrier, 0, partial).distanceToSqr(entity.position());
        double right = anchor(carrier, 1, partial).distanceToSqr(entity.position());
        return new StorePose(carrier, left <= right ? 0 : 1);
    }

    static float blend(float age) {
        return FlightMotion.ease(age / 16f);
    }

    static Vec3 position(Entity entity, float partial, float age, Vec3 measured) {
        if (age >= 16) {
            poses.remove(entity);
            return measured;
        }
        StorePose pose = poses.computeIfAbsent(entity, key -> find(key, partial));
        if (pose == null || pose.plane.isRemoved()) return measured;
        Vec3 start = anchor(pose.plane, pose.index, partial).subtract(0, entity.getBbHeight() * .5, 0);
        return start.lerp(measured, blend(age));
    }

    static Vec3 facing(Entity entity, float partial, float age) {
        Vec3 look = entity.getViewVector(partial);
        StorePose pose = poses.get(entity);
        if (pose == null || pose.plane.isRemoved() || age >= 16) return look;
        return pose.plane.getViewVector(partial).lerp(look, blend(age)).normalize();
    }

    static float roll(Entity entity, float age) {
        StorePose pose = poses.get(entity);
        return pose == null ? 0 : pose.plane.getRoll() * (1 - blend(age));
    }
}
