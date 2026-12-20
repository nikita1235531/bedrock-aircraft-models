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

    private static final String[] INTERIOR={"move_fb_dashboard","pilot_panel","pilot_side_consoles",
        "seat_center","seat_left","seat_right","console_center","console_left","console_right","instrument_deck",
        "move_fb_dials","move_fb_panel_trim","move_fb_switches","move_fb_ready","move_fb_gear","move_fb_warn",
        "move_fb_stick_center","move_fb_stick_left","move_fb_stick_right","move_fb_power_center","move_fb_power_left","move_fb_power_right",
        "move_fb_pedal_center1","move_fb_pedal_center-1","move_fb_pedal_left1","move_fb_pedal_left-1","move_fb_pedal_right1","move_fb_pedal_right-1"};
    private final CrewView crew;
    FlightRenderer(EntityRendererProvider.Context context) {
        super(context); crew=new CrewView(context);
    }

    @Override
    public void render(VehicleEntity plane,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light) {
        super.render(plane,yaw,partial,stack,buffers,light);
        FlightMotion m=states.get(plane);
        if(!plane.isWreck() && m!=null && m.detail==0) {
            float gain=AircraftLights.brightness((FlightPlane)plane,m,partial);
            if(gain>.01f)AircraftLights.project((FlightPlane)plane,partial,gain,stack,buffers);
        }
    }

    @Override
    public void transformCustomModelPart(VehicleEntity plane, VehicleModelInstance model,
                                          PoseStack stack, float yaw, float partial) {
        super.transformCustomModelPart(plane, model, stack, yaw, partial);
        var effects=Atmosphere.effects((FlightPlane)plane);
        effects.model=model.baseModel();
        // Keep glass out of the depth buffer until all opaque mesh and cockpit parts are drawn.
        BoneState glass = model.getBone("move_fb_glass");
        if (glass != null) glass.visible = false;
        BoneState screenGlass = model.getBone("move_fb_windscreen");
        if (screenGlass != null) screenGlass.visible = false;
        FlightMotion m = states.computeIfAbsent(plane, key -> new FlightMotion());
        float speed = (float)plane.getDeltaMovement().length();
        double time = plane.tickCount + (double)partial;
        boolean parked = plane.onGround() && !plane.isVehicle() && speed < .035f;
        m.update(time, parked, plane.isWreck(), plane.getSynchedGearRot(), speed, plane.getPower());
        double roll=plane.position().subtract(plane.xo,plane.yo,plane.zo)
                .dot(Vec3.directionFromRotation(0,plane.getYRot()));
        boolean piloted=plane.getFirstPassenger()!=null && !plane.isWreck() && !((FlightPlane)plane).blackout();
        m.updateAilerons(time,piloted && plane.leftInputDown(),piloted && plane.rightInputDown(),
            piloted ? plane.getMouseMoveSpeedX() : 0);
        m.animate(time,plane.onGround(),((FlightPlane)plane).folded(),speed,
            net.minecraft.util.Mth.wrapDegrees(plane.getYRot()-plane.yRotO),plane.getXRot()-plane.xRotO,roll);
        Minecraft mc=Minecraft.getInstance();
        m.detail=Presentation.detail(m.detail,mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(plane.position()),
            mc.player!=null && mc.player.getVehicle()==plane);
        for(String name:INTERIOR){
            var part=model.getBone(name);
            if(part!=null)part.visible=m.detail==0;
        }
        var screen=model.getBone("move_fb_displays");
        if(screen!=null)screen.visible=false;
        if(m.detail==0)Cockpit.pose((FlightPlane)plane,model,m,partial);
        var frame=model.getBone("pilot_glass_frame");
        if(frame!=null)frame.visible=m.detail<2;
        BoneState lens=model.getBone("move_fb_lenses");
        if(lens!=null)lens.illuminated=AircraftLights.brightness((FlightPlane)plane,m,partial)>.15f;
        AirframePose.apply(model::getBone, m, ((FlightPlane)plane).sweep(partial),((FlightPlane)plane).wings());
        var stores=((FlightPlane)plane).stores();
        for(int i=0;i<stores.size();i++){
            String id=stores.get(i);
            boolean storm=id.equals("storm_shadow");
            var gun=plane.getGunData(storm?"Storm":id);
            int remaining=gun==null?0:gun.ammo.get();
            int slots=i==0 && ((FlightPlane)plane).isMig()?4:2;
            for(int j=1;j<=slots;j++){
                var rack=model.getBone(storm?"move_fb_store_"+j:"move_fb_rack_"+i+"_"+j);
                if (storm && rack != null) {
                    var pivot = rack.definition();
                    var center = new org.joml.Vector3f(pivot.pivotX(), pivot.pivotY(), pivot.pivotZ());
                    StorePose.remember((FlightPlane) plane, j, center.mulPosition(model.getGlobalTransform(rack.index())));
                }
                if(rack!=null)rack.visible=!plane.isWreck() && m.detail<2 && j<=remaining;
            }
        }
        BoneState hood = model.getBone("move_fb_canopy");
        if (hood != null) hood.rotation.rotateX(screenGlass == null
                ? .79f*FlightMotion.ease(m.canopy) : m.hoodAngle(((FlightPlane)plane).isSu30()));
        for (int i=-1; i<=1; i++) {
            BoneState leg = model.getBone("move_gear_"+i);
            if (leg == null) continue;
            var hatch=model.getBone("move_fb_hatch_"+i);
            if(hatch!=null){
                // The two supplied Blockbench clips are reverses of each other.
                var wheel=model.getBone("move_fb_wheel_"+i);
                FlankerGear.apply(leg,wheel,hatch,i,((FlightPlane)plane).isSu30(),m);
                if(i==0 && lens!=null)lens.visible=leg.visible;
                continue;
            }
            float t = m.legTravel();
            leg.visible = t < .999f;
            BoneState wheel=model.getBone("move_fb_wheel_"+i);
            if(wheel!=null){
                wheel.visible=leg.visible;
                if(i==0)wheel.rotation.rotateY(-m.steer*(1-t));
                float spin=m.wheelAngle(i==0,((FlightPlane)plane).isSu24());
                wheel.rotation.rotateX(spin);
                BoneState suspension=wheel;
                if(i!=0){
                    var bogie=model.getBone("move_fb_bogie_"+i);
                    var aft=model.getBone("move_fb_aft_wheel_"+i);
                    if(bogie!=null && aft!=null){
                        suspension=bogie;
                        bogie.visible=aft.visible=leg.visible;
                        aft.rotation.rotateX(spin);
                    }
                }
                suspension.y-=.68f*(1-m.compression)*(1-t);
            }
            if(i==0 && lens!=null)lens.visible=leg.visible;
            leg.rotation.rotateX(-1.55f*t);
            if (!((FlightPlane)plane).isSu24()) leg.y += 5.6f*t;
        }
        FlightPlane aircraft=(FlightPlane)plane;
        boolean burnt=plane.isWreck() && plane.getSympatheticDetonated();
        var canopy=model.getBone("move_fb_canopy");
        if(canopy!=null)canopy.visible=!burnt;
        if(burnt && frame!=null)frame.visible=false;
        for (int side : new int[]{-1,1}) {
            String suffix = side==1 ? "l" : "r";
            var nozzle=model.getBone("move_fb_nozzle_"+suffix);
            if(nozzle!=null)nozzle.visible=!burnt;
            BoneState tail=model.getBone("move_fb_tail_"+suffix);
            if(tail!=null){
                tail.visible=!aircraft.tailGone() && !plane.isWreck() && plane.getHealth()>0;
            }
            BoneState jet = model.getBone("move_fb_jet_"+suffix);
            // Keep the pivot, hide the old opaque stepped mesh.
            if(jet!=null)jet.visible=false;
        }
    }

    @Override
    public void renderCustomPart(VehicleEntity plane, VehicleModelInstance model, PoseStack stack,
                                 float yaw, float partial, MultiBufferSource buffers, int light) {
        super.renderCustomPart(plane, model, stack, yaw, partial, buffers, light);
        FlightMotion state = states.get(plane);
        if (state != null && !plane.isWreck()) {
            FlightPlane p = (FlightPlane) plane;
            EngineLights lights = Atmosphere.lights(p);
            var plume = p.isMig() ? Afterburner.Plume.MIG
                    : p.isSu24() ? Afterburner.Plume.FENCER : Afterburner.Plume.FLANKER;
            float time = plane.tickCount + partial;
            float pulse = EngineLights.flash(time) * FlightMotion.ease(lights.electrical(partial) / 6);
            if (state.detail == 0) AircraftLights.beacon(p, stack, buffers, pulse);
            var pose = stack.last().pose();
            var camera = new org.joml.Matrix4f(pose).invert()
                    .transformPosition(0, 0, 0, new org.joml.Vector3f());
            for (int side = 0; side < 2; side++) {
                boolean right = side == 1;
                BoneState jet = model.getBone(right ? "move_fb_jet_r" : "move_fb_jet_l");
                if (jet == null) continue;
                boolean damaged = right ? plane.getSubEngineDamaged() : plane.getMainEngineDamaged();
                float flame = damaged ? 0f : state.flame;
                float ignition = damaged ? 0f : lights.ignition(right, partial);
                float heat = lights.heat(right, partial);
                float glow = Math.max(heat, .54f * AircraftLights.radiance(ignition, 0f, 0f));
                var pivot = jet.definition();
                float x = pivot.pivotX(), y = pivot.pivotY(), z = pivot.pivotZ();
                float dx = camera.x - x, dy = camera.y - y, dz = camera.z - z;
                float distance = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                float jetTime = time + x;
                float aperture = state.aperture();
                if (flame > .005f) {
                    var out = buffers.getBuffer(RenderType.lightning());
                    float lateral = Math.max(.35f, (float) Math.sqrt(dx * dx + dy * dy + .029f * dz * dz));
                    Afterburner.draw(plume, flame, jetTime, state.detail, dx / lateral, dy / lateral,
                            (px, py, pz, r, g, b, a) -> out.addVertex(pose, x + px * aperture,
                                    y + py * aperture, z + pz).setColor(r, g, b, a));
                }
                AircraftLights.nozzle(stack, buffers, x, y, z + .025f, glow, flame, aperture,
                        dz / Math.max(.001f, distance), jetTime, state.detail);
                if (state.detail < 2) {
                    float power = damaged ? 0f : HazeWave.jetStrength(plane.getPower(), flame, ignition);
                    float haze = Math.min(1f, .86f * power + .43f * heat);
                    HeatHaze.addPlume(stack, x, y, z + .18f,
                            1.6f + power * plume.length, plume.width * (.42f + .32f * power),
                            haze, time * plume.rate + x * 17);
                }
            }
        }
        BoneState glass = model.getBone("move_fb_glass");
        if(state!=null && state.detail==2)return;
        if(plane.isWreck() && plane.getSympatheticDetonated())return;
        if(state==null || state.detail==0)crew.draw((FlightPlane)plane,stack,buffers,light,model);
        Cockpit.render((FlightPlane)plane, model, stack, buffers);
        if (glass == null) return;
        Minecraft mc = Minecraft.getInstance();
        boolean inside = mc.options.getCameraType().isFirstPerson() && mc.player != null
                && mc.player.getVehicle() == plane;
        // A single curved sheet is visible from both sides.
        float opacity = inside ? .16f : .32f;
        BoneState windscreen = model.getBone("move_fb_windscreen");
        glass.visible = true;
        if (windscreen != null) windscreen.visible = true;
        try {
            if (windscreen != null) model.renderSingleBonePass(stack, windscreen.index(),
                buffers.getBuffer(CanopyLayer.GLASS.apply(CANOPY)),
                light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity, false, false);
            model.renderSingleBonePass(stack, model.getIndex("move_fb_glass"),
                buffers.getBuffer(CanopyLayer.GLASS.apply(CANOPY)),
                light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity, false, false);
            if(inside && !plane.isWreck() && state!=null && state.canopy<.05f)
                RainGlass.draw(plane,model,stack,buffers,partial,light);
        } finally {
            glass.visible = false;
            if (windscreen != null) windscreen.visible = false;
        }
    }
}
