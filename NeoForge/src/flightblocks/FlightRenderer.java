package flightblocks;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.atsuishio.superbwarfare.client.renderer.entity.BasicVehicleRenderer;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import java.util.WeakHashMap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

final class FlightRenderer extends BasicVehicleRenderer {
    private static final ResourceLocation CANOPY = ResourceLocation.fromNamespaceAndPath(
            "flightblocks", "textures/bedrock/canopy.png");
    private final WeakHashMap<VehicleEntity,FlightMotion> states = new WeakHashMap<>();

    private final CrewView crew;
    FlightRenderer(EntityRendererProvider.Context context) {
        super(context); crew=new CrewView(context);
    }

    @Override
    public void render(VehicleEntity plane,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light) {
        super.render(plane,yaw,partial,stack,buffers,light);
        FlightMotion m=states.get(plane);
        if(m!=null && AircraftLights.enabled((FlightPlane)plane,m))
            AircraftLights.project((FlightPlane)plane,partial,stack,buffers);
    }

    @Override
    public void transformCustomModelPart(VehicleEntity plane, VehicleModelInstance model,
                                          PoseStack stack, float yaw, float partial) {
        super.transformCustomModelPart(plane, model, stack, yaw, partial);
        // Keep glass out of the depth buffer until all opaque mesh and cockpit parts are drawn.
        BoneState glass = model.getBone("move_fb_glass");
        if (glass != null) glass.visible = false;
        FlightMotion m = states.computeIfAbsent(plane, key -> new FlightMotion());
        float speed = (float)plane.getDeltaMovement().length();
        double time = plane.tickCount + (double)partial;
        boolean parked = plane.onGround() && !plane.isVehicle() && speed < .035f;
        m.update(time, parked, plane.isWreck(), plane.getSynchedGearRot(), speed, plane.getPower());
        double roll=plane.position().subtract(plane.xo,plane.yo,plane.zo)
                .dot(Vec3.directionFromRotation(0,plane.getYRot()));
        m.animate(time,plane.onGround(),((FlightPlane)plane).folded(),speed,
            net.minecraft.util.Mth.wrapDegrees(plane.getYRot()-plane.yRotO),plane.getXRot()-plane.xRotO,roll);
        Cockpit.pose((FlightPlane)plane, model, m);
        BoneState lens=model.getBone("move_fb_lenses");
        if(lens!=null)lens.illuminated=AircraftLights.enabled((FlightPlane)plane,m);
        AirframePose.apply(model::getBone, m, ((FlightPlane)plane).sweep(partial));
        if(((FlightPlane)plane).isSu24()){
            var storm = plane.getGunData("Storm");
            int stores = storm == null ? 0 : storm.ammo.get();
            for (int slot=1;slot<=2;slot++) {
                BoneState store = model.getBone("move_fb_store_"+slot);
                if (store!=null) store.visible = !plane.isWreck() && slot<=stores;
            }
            var r27 = plane.getGunData("r27");
            int remaining = r27 == null ? 0 : r27.ammo.get();
            for (int slot = 1; slot <= 2; slot++) {
                BoneState rack = model.getBone("move_fb_rack_1_" + slot);
                if (rack != null) rack.visible = !plane.isWreck() && slot <= remaining;
            }
        } else {
            int slots=((FlightPlane)plane).isMig()?1:2;
            for(int i=0;i<slots;i++){
                var data=plane.getGunData(0,i);
                int left=data==null?0:data.ammo.get();
                for(int j=1;j<=4/slots;j++){
                    var part=model.getBone("move_fb_rack_"+i+"_"+j);
                    if(part!=null)part.visible=!plane.isWreck() && j<=left;
                }
            }
        }
        BoneState hood = model.getBone("move_fb_canopy");
        if (hood != null) hood.rotation.rotateX(.79f*FlightMotion.ease(m.canopy));
        for (int i=-1; i<=1; i++) {
            BoneState leg = model.getBone("move_gear_"+i);
            if (leg == null) continue;
            float t = FlightMotion.ease(m.gear);
            leg.visible = t < .999f;
            BoneState wheel=model.getBone("move_fb_wheel_"+i);
            if(wheel!=null){
                wheel.visible=leg.visible;
                wheel.rotation.rotateX(m.wheelAngle(i==0,((FlightPlane)plane).isSu24()));
                wheel.y-=.68f*(1-m.compression)*(1-t);
            }
            if(i==0 && lens!=null)lens.visible=leg.visible;
            leg.rotation.rotateX(-1.55f*t);
            if (!((FlightPlane)plane).isSu24()) leg.y += 5.6f*t;
        }
        for (int side : new int[]{-1,1}) {
            String suffix = side==1 ? "l" : "r";
            BoneState tail=model.getBone("move_fb_tail_"+suffix);
            if(tail!=null)tail.rotation.rotateX(-.24f*m.pitch+side*.06f*m.turn);
            BoneState jet = model.getBone("move_fb_jet_"+suffix);
            if (jet != null) {
                jet.visible = m.flame > .01f;
                jet.illuminated = true;
                jet.zScale = m.flame*(1f+.075f*(float)Math.sin(time*1.77+side));
                jet.xScale = jet.yScale = .68f+.32f*m.flame;
            }
        }
    }

    @Override
    public void renderCustomPart(VehicleEntity plane, VehicleModelInstance model, PoseStack stack,
                                 float yaw, float partial, MultiBufferSource buffers, int light) {
        super.renderCustomPart(plane, model, stack, yaw, partial, buffers, light);
        FlightMotion state = states.get(plane);
        if (state != null && !plane.isWreck()) {
            float power = Math.clamp(plane.getPower() * .56f + state.flame * .44f, 0f, 1f);
            for (String name : new String[]{"move_fb_jet_l","move_fb_jet_r"}) {
                BoneState jet = model.getBone(name);
                if (jet == null) continue;
                var pivot = jet.definition();
                AircraftLights.nozzle(stack,buffers,pivot.pivotX(),pivot.pivotY(),pivot.pivotZ()+.02f,
                        state.flame,plane.tickCount+partial);
                HeatHaze.add(stack,pivot.pivotX(),pivot.pivotY(),pivot.pivotZ()+.18f,
                    2.8f+power*2.7f,.63f,power,plane.tickCount+partial+pivot.pivotX()*3);
            }
        }
        BoneState glass = model.getBone("move_fb_glass");
        crew.draw((FlightPlane)plane,stack,buffers,light,model);
        Cockpit.render((FlightPlane)plane, model, stack, buffers);
        if (glass == null) return;
        Minecraft mc = Minecraft.getInstance();
        boolean inside = mc.options.getCameraType().isFirstPerson() && mc.player != null
                && mc.player.getVehicle() == plane;
        // The panes are closed boxes with inner faces. Cull the far face to avoid double tint.
        float opacity = inside ? .30f : .39f;
        glass.visible = true;
        try {
            model.renderSingleBonePass(stack, model.getIndex("move_fb_glass"),
                buffers.getBuffer(RenderType.entityTranslucentCull(CANOPY)),
                light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity, true, false);
        } finally {
            glass.visible = false;
        }
    }
}
