package flightblocks;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.atsuishio.superbwarfare.client.renderer.entity.BasicVehicleRenderer;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

final class FlightRenderer extends BasicVehicleRenderer {
    private final WeakHashMap<VehicleEntity,FlightMotion> states = new WeakHashMap<>();

    FlightRenderer(EntityRendererProvider.Context context) {
        super(context);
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
        boolean live=!plane.isWreck();
        m.animate(time,plane.onGround(),((FlightPlane)plane).folded(),speed,
            net.minecraft.util.Mth.wrapDegrees(plane.getYRot()-plane.yRotO),plane.getXRot()-plane.xRotO);
        BoneState dials=model.getBone("move_fb_dials");
        if(dials!=null)dials.illuminated=live && plane.isVehicle();
        BoneState lens=model.getBone("move_fb_lenses");
        if(lens!=null)lens.illuminated=live && m.gear<.1f;
        BoneState brake=model.getBone("move_fb_brake");
        if(brake!=null)brake.rotation.rotateX(-.72f*FlightMotion.ease(m.brake));
        if(plane.getType()==FlightBlocks.FENCER.get()){
            var storm = plane.getGunData(0,2);
            int stores = storm == null ? 0 : storm.ammo.get();
            for (int slot=1;slot<=2;slot++) {
                BoneState store = model.getBone("move_fb_store_"+slot);
                if (store!=null) store.visible = !plane.isWreck() && slot<=stores;
            }
        }
        if(plane.getType()!=FlightBlocks.FENCER.get()){
            int slots=plane.getType()==FlightBlocks.MIG.get()?1:2;
            for(int i=0;i<slots;i++){
                var data=plane.getGunData(0,i);
                int left=data==null?0:data.ammo.get();
                for(int j=1;j<=4/slots;j++){
                    var part=model.getBone("move_fb_rack_"+i+"_"+j);
                    if(part!=null)part.visible=!plane.isWreck() && j<=left;
                }
            }
        }
        var rockets = plane.getGunData(0,0);
        int remaining = rockets == null ? 0 : rockets.ammo.get();
        if(plane.getType()==FlightBlocks.FENCER.get())for (int i=0; i<28; i++) {
            BoneState tip = model.getBone("move_fb_round_"+i);
            if (tip != null) tip.visible = !plane.isWreck() && i < remaining;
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
                wheel.rotation.rotateX(-m.wheel/(i==0?4.16f:5.84f));
                wheel.y-=.68f*(1-m.compression)*(1-t);
            }
            if(i==0 && lens!=null)lens.visible=leg.visible;
            leg.rotation.rotateX(-1.55f*t);
            if (plane.getType() != FlightBlocks.FENCER.get()) leg.y += 5.6f*t;
        }
        for (int side : new int[]{-1,1}) {
            String suffix = side==1 ? "l" : "r";
            if (plane.getType() == FlightBlocks.FENCER.get()) {
                BoneState wing = model.getBone("move_fb_sweep_"+suffix);
                if (wing != null) wing.rotation.rotateY(side*.49f*((FlightPlane)plane).sweep(partial));
            }
            BoneState fold=model.getBone("move_fb_fold_"+suffix);
            if(fold!=null)fold.rotation.rotateZ(-side*1.72f*FlightMotion.ease(m.fold));
            BoneState flap=model.getBone("move_fb_flap_"+suffix);
            if(flap!=null)flap.rotation.rotateX(.38f*FlightMotion.ease(m.flaps));
            BoneState ail=model.getBone("move_fb_ail_"+suffix);
            if(ail!=null)ail.rotation.rotateX(side*.26f*m.turn);
            BoneState tail=model.getBone("move_fb_tail_"+suffix);
            if(tail!=null)tail.rotation.rotateX(-.24f*m.pitch+side*.06f*m.turn);
            BoneState rudder=model.getBone("move_fb_rudder_"+suffix);
            if(rudder!=null)rudder.rotation.rotateY(-.32f*m.turn);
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
        BoneState glass = model.getBone("move_fb_glass");
        if (glass == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType().isFirstPerson() && mc.player != null
                && mc.player.getVehicle() == plane) return;
        glass.visible = true;
        try {
            model.renderSingleBonePass(stack, model.getIndex("move_fb_glass"),
                buffers.getBuffer(RenderType.entityTranslucentCull(getTextureLocation(plane))),
                light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, .68f, true, false);
        } finally {
            glass.visible = false;
        }
    }
}
