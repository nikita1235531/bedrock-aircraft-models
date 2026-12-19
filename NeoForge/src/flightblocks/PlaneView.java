package flightblocks;

import com.atsuishio.superbwarfare.event.ClientEventHandler;
import com.atsuishio.superbwarfare.event.ClientMouseHandler;
import com.atsuishio.superbwarfare.tools.CameraTool;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.BakedBoneDefinition;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector4d;

final class PlaneView {
    static final net.minecraft.client.KeyMapping SHOT = new net.minecraft.client.KeyMapping(
        "key.flightblocks.shot", org.lwjgl.glfw.GLFW.GLFW_KEY_Y, "key.categories.flightblocks");
    private int shot;

    // Optional eye marker on a replacement Su-34 model. Baked coordinates
    // are in blocks, with both X and Z reversed relative to vehicle space.
    static BakedBoneDefinition cockpitEye(FlightPlane plane) {
        if (!plane.isSu34()) return null;
        var model = Atmosphere.effects(plane).model;
        if (model == null) return null;
        int i = model.getIndex("move_fb_eye");
        return i < 0 ? null : model.bones()[i];
    }

    void cycle() {
        shot = (shot + 1) % 3;
        var mc = Minecraft.getInstance();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                "flightblocks.shot." + shot), true);
    }

    private Vec3 mounted(FlightPlane plane, float partial) {
        var matrix = plane.getVehicleTransform(partial);
        boolean mig = plane.isMig();
        boolean flank = plane.flanker();
        double aft = mig ? 7.7 : flank ? 9.2 : 10.3;
        double span = mig ? 5.79 : flank ? 7.41 : 8.95;
        double back = mig ? 3.6 : flank ? 4.3 : 5.95;
        if (!mig && !flank) {
            double a = .49 * plane.sweep(partial);
            span = 2.56 + 6.39 * (Math.cos(a) - .46 * Math.sin(a));
            back += 6.39 * (Math.sin(a) + .46 * (Math.cos(a) - 1));
        }
        var anchor = shot == 1 ? plane.transformPosition(matrix, span+.65, flank && plane.folded()?5.4:3.85, -back-.6)
                               : plane.transformPosition(matrix, 0, 6.3, -aft-1.6);
        Vec3 pivot = plane.getPosition(partial).add(0,plane.getRotateOffsetHeight(),0);
        return CameraTool.maxZoom(anchor, new Matrix4d().translation(pivot.x,pivot.y,pivot.z));
    }

    private double lean;
    private final ChaseView.Lag lag=new ChaseView.Lag();
    private long leanTime;
    private final LookMotion look = new LookMotion();

    private final ViewTransition transition=new ViewTransition();
    private int sampledTick=-1,sampledMode=-1;
    private float sampledPartial=-1;
    private Vec3 position;

    Vec2 angles(FlightPlane plane,float partial,Player player,boolean firstPerson){
        if(firstPerson){
            transition.reset();
            lag.reset();
            sampledTick=-1;
            return rawAngles(plane,partial,player,true);
        }
        sample(plane,partial,player);
        return transition.heading();
    }

    private Vec2 rawAngles(FlightPlane plane, float partial, Player player, boolean firstPerson) {
        Minecraft mc = Minecraft.getInstance();
        boolean front = !firstPerson && mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT;
        if (shot != 0 && !firstPerson && !front) {
            var target = plane.transformPosition(plane.getVehicleTransform(partial),0,2.7,shot == 1 ? 2 : 0);
            return ChaseView.aim(mounted(plane,partial),new Vec3(target.x,target.y,target.z),Vec2.ZERO);
        }
        look.update(System.nanoTime(), firstPerson ? 0 : front ? 2 : 1,
            mc.screen == null && mc.isWindowActive() && ClientEventHandler.isFreeCam(player),
            ClientMouseHandler.freeCameraYaw, ClientMouseHandler.freeCameraPitch);
        float yaw = plane.getYaw(partial) + (front ? 180 : 0) + (float)look.yaw;
        long now=System.nanoTime();
        double dt=(now-leanTime)*1.e-9;
        leanTime=now;
        if(!firstPerson || dt>.5 || dt<0)lean=0;
        else {
            double turn=LookMotion.wrap(plane.getYRot()-plane.yRotO);
            double target=ClientEventHandler.isFreeCam(player)?0:Math.clamp(turn*1.35,-3.2,3.2);
            lean+=(target-lean)*Presentation.blend(dt,8);
        }
        yaw+=(float)lean;
        double pitch = plane.getPitch(partial);
        pitch = firstPerson ? pitch + look.pitch
            : 12 * Math.cos(Math.toRadians(pitch)) + look.pitch + (front ? -1 : 1) * pitch;
        if (!firstPerson && plane.onGround()) pitch = Math.max(4, pitch);
        return new Vec2(yaw, (float)Math.clamp(pitch, -90.0, 90.0));
    }

    Vec3 orbit(FlightPlane plane, float partial, Player player) {
        sample(plane,partial,player);
        return position;
    }
    private void sample(FlightPlane plane,float partial,Player player){
        int next=Minecraft.getInstance().options.getCameraType()==CameraType.THIRD_PERSON_FRONT?3:shot;
        if(sampledMode==next && sampledTick==plane.tickCount && sampledPartial==partial)return;
        sampledMode=next;sampledTick=plane.tickCount;sampledPartial=partial;
        Vec3 pivot=plane.getPosition(partial).add(0,plane.getRotateOffsetHeight(),0);
        Vec2 angles=rawAngles(plane,partial,player,false);
        double time=(plane.tickCount+(double)partial)/20.;
        if(next==0 && !plane.onGround() && !ClientEventHandler.isFreeCam(player))
            angles=lag.sample(time,angles);
        else lag.reset();
        Vec3 desired=rawOrbit(plane,partial,angles);
        transition.sample(next,(plane.tickCount+(double)partial)/20.,desired.subtract(pivot),angles);
        Vec3 eye=pivot.add(transition.offset());
        position=CameraTool.maxZoom(new Vector4d(eye.x,eye.y,eye.z,1),new Matrix4d().translation(pivot.x,pivot.y,pivot.z));
    }
    private Vec3 rawOrbit(FlightPlane plane,float partial,Vec2 angles){
        if (shot != 0 && Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_BACK)
            return mounted(plane,partial);

        double base = plane.isMig() ? 17 : plane.flanker() ? 21 : 23;
        double distance = Math.clamp(base + ClientMouseHandler.custom3pDistanceLerp, base * .7, 55.0);
        Vec3 pivot = plane.getPosition(partial).add(0, plane.getRotateOffsetHeight(), 0);
        Vec3 eye = pivot.subtract(Vec3.directionFromRotation(angles.y, angles.x).scale(distance));
        return CameraTool.maxZoom(new Vector4d(eye.x, eye.y, eye.z, 1), new Matrix4d().translation(pivot.x, pivot.y, pivot.z));
    }
}
