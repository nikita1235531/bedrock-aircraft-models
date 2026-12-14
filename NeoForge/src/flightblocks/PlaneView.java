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

    Vec2 angles(FlightPlane plane, float partial, Player player, boolean cabin) {
        Minecraft mc = Minecraft.getInstance();
        boolean front = !cabin && mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT;
        look.update(System.nanoTime(), cabin ? 0 : front ? 2 : 1,
            mc.screen == null && mc.isWindowActive() && ClientEventHandler.isFreeCam(player),
            ClientMouseHandler.freeCameraYaw, ClientMouseHandler.freeCameraPitch);
        float yaw = plane.getYaw(partial) + (front ? 180 : 0) + (float)look.yaw;
        double tilt = plane.getPitch(partial);
        double pitch = cabin ? tilt + look.pitch : 12 + look.pitch + (front ? -1 : 1) * Math.clamp(tilt, -55, 55);
        if (!cabin && plane.onGround()) pitch = Math.max(4, pitch);
        return new Vec2(yaw, (float)Math.clamp(pitch, -88, 88));
    }

    Vec3 orbit(FlightPlane plane, float partial, Player player) {
        Vec2 angles = angles(plane, partial, player, false);
        double radius = plane.getType() == FlightBlocks.MIG.get() ? 17 :
                        plane.getType() == FlightBlocks.FLANKER.get() ? 21 : 23;
        radius = Math.clamp(radius + ClientMouseHandler.custom3pDistanceLerp, radius*.7, 55);
        Vec3 center = plane.getPosition(partial).add(0,plane.getRotateOffsetHeight(),0);
        Vec3 eye = center.subtract(Vec3.directionFromRotation(angles.y, angles.x).scale(radius));
        return CameraTool.maxZoom(new Vector4d(eye.x, eye.y, eye.z, 1),
                new Matrix4d().translation(center.x, center.y, center.z));
    }
}
