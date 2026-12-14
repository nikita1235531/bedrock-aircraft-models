package flightblocks;

import com.atsuishio.superbwarfare.event.ClientEventHandler;
import com.atsuishio.superbwarfare.event.ClientMouseHandler;
import com.atsuishio.superbwarfare.tools.CameraTool;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector4d;

final class PlaneView {
    private final LookMotion look = new LookMotion();

    Vec2 angles(FlightPlane plane, float partial, Player player, boolean firstPerson) {
        Minecraft mc = Minecraft.getInstance();
        boolean front = !firstPerson && mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT;
        look.update(System.nanoTime(), firstPerson ? 0 : front ? 2 : 1,
            mc.screen == null && mc.isWindowActive() && ClientEventHandler.isFreeCam(player),
            ClientMouseHandler.freeCameraYaw, ClientMouseHandler.freeCameraPitch);
        float yaw = plane.getYaw(partial) + (front ? 180 : 0) + (float)look.yaw;
        double pitch = plane.getPitch(partial);
        pitch = firstPerson ? pitch + look.pitch
            : 12 + look.pitch + (front ? -1 : 1) * Math.clamp(pitch, -55.0, 55.0);
        if (!firstPerson && plane.onGround()) pitch = Math.max(4, pitch);
        return new Vec2(yaw, (float)Math.clamp(pitch, -88.0, 88.0));
    }

    Vec3 orbit(FlightPlane plane, float partial, Player player) {
        Vec2 angles = angles(plane, partial, player, false);
        double base = plane.getType() == FlightBlocks.MIG.get() ? 17 : plane.getType() == FlightBlocks.FLANKER.get() ? 21 : 23;
        double distance = Math.clamp(base + ClientMouseHandler.custom3pDistanceLerp, base * .7, 55.0);
        Vec3 pivot = plane.getPosition(partial).add(0, plane.getRotateOffsetHeight(), 0);
        Vec3 eye = pivot.subtract(Vec3.directionFromRotation(angles.y, angles.x).scale(distance));
        return CameraTool.maxZoom(new Vector4d(eye.x, eye.y, eye.z, 1), new Matrix4d().translation(pivot.x, pivot.y, pivot.z));
    }
}
