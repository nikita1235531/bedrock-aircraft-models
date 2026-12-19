package flightblocks;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid="flightblocks", value={Dist.CLIENT})
public final class Cockpit {
    static final KeyMapping CYCLE=key("cycle",89);
    static final KeyMapping CONSOLE=key("console",org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_BRACKET);
    static final KeyMapping RACKS=key("racks",org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_BRACKET);

    static Stations seat(FlightPlane plane){
        if(plane.isMig())return Stations.MIG;
        if(!plane.isSu24())return Stations.FLANKER;
        return plane.navigator(Minecraft.getInstance().player)?Stations.NAV:Stations.PILOT;
    }

    static int ammo(FlightPlane plane,int slot){
        var gun=plane.getGunData(0,slot);
        return gun==null?0:gun.ammo.get();
    }

    static void tile(GuiGraphics g,FlightPlane plane,int index,int x,int y,int size){
        refresh(plane);
        g.blit(id,x,y,size,size,index*64f,0f,64,64,256,256);
    }
    private static FlightPlane receiver, crewPlane;
    private static net.minecraft.core.BlockPos lastWaypoint;
    private static void routeNotice(FlightPlane plane){
        if(plane!=crewPlane){
            lastWaypoint=null;
            crewPlane=plane;
        }
        if(plane==null || !plane.isSu24())return;
        var waypoint=plane.waypoint();
        if(java.util.Objects.equals(waypoint,lastWaypoint))return;
        lastWaypoint=waypoint;
        var player=Minecraft.getInstance().player;
        player.displayClientMessage(waypoint==null?
            net.minecraft.network.chat.Component.translatable("flightblocks.nav.clear"):
            net.minecraft.network.chat.Component.translatable("flightblocks.nav.shared",waypoint.getX(),waypoint.getZ()),true);
    }

    private static int receivedAt;
    private static java.util.List<Scope.Dot> dots=java.util.List.of();
    static void receive(java.util.List<Integer> data){
        var p=Minecraft.getInstance().player;
        if(p==null || !(p.getVehicle() instanceof FlightPlane plane) || data.isEmpty() || (data.size()-1)%Scope.DOT_FIELDS!=0 || data.get(0)!=plane.getId())return;
        receiver=plane;
        receivedAt=plane.tickCount;
        var list=new java.util.ArrayList<Scope.Dot>();
        for (int i = 1; i < data.size(); i += Scope.DOT_FIELDS) {
            list.add(new Scope.Dot(data.get(i), data.get(i+1), data.get(i+2), data.get(i+3), data.get(i+4)));
        }
        dots=list;
    }
    static java.util.List<Scope.Dot> dots(FlightPlane plane){
        return plane==receiver && plane.tickCount-receivedAt<=15?dots:java.util.List.of();
    }
    static final KeyMapping CONTROLS = key("controls", 79);
    static int brightness=100;
    static boolean night, analog=true, hands=true, strip=true;
    static void invalidate(){lastFrame=-1;}
    private static PanelPixels.Layout layout(FlightPlane p){
        return p.isMig()?PanelPixels.Layout.MIG:p.isSu24()?PanelPixels.Layout.FENCER:PanelPixels.Layout.FLANKER;
    }

    static final KeyMapping EXPAND = Cockpit.key("panel", 73);
    static final KeyMapping ZOOM = Cockpit.key("range", 85);
    static final KeyMapping NORTH = Cockpit.key("north", 78);
    private static final PanelPixels canvas = new PanelPixels();
    private static DynamicTexture texture;
    private static final int[] previous=new int[PanelPixels.SIZE*PanelPixels.ROWS];
    private static ResourceLocation id;
    private static boolean expanded;
    private static boolean north;
    private static int range = 1024;
    private static int lastFrame = -1;
    private static int lastPlane = -1;
    private static Stations lastSeat;
    private static final String[] SINGLE = {"center"};
    private static final String[] PAIR = {"left", "right"};

    private static KeyMapping key(String string, int n) {
        return new KeyMapping("key.flightblocks." + string, n, "key.categories.flightblocks");
    }

    static void pose(FlightPlane plane, VehicleModelInstance model, FlightMotion motion, float partial) {
        boolean powered = plane.isVehicle() && !plane.isWreck();
        BoneState display = model.getBone("move_fb_displays");
        if (display == null) {
            return;
        }
        display.visible = false;
        var dials=model.getBone("move_fb_dials");
        float bus=powered ? Atmosphere.lights(plane).electrical(1) : 0;
        boolean glow=bus>=4 && night && plane==local() && brightness>=50;
        float shake=Atmosphere.lights(plane).vibration(partial);
        var dash=model.getBone("move_fb_dashboard");
        if(dash!=null){dash.y+=shake;dash.x+=shake*.38f;}
        if(dials!=null)dials.illuminated=glow;
        var switches=model.getBone("move_fb_switches");
        if(switches!=null)switches.illuminated=glow && bus>=8;
        var trim=model.getBone("move_fb_panel_trim");
        if(trim!=null)trim.illuminated=glow && bus>=12;
        model.getBone("move_fb_ready").illuminated = bus>=24;
        model.getBone("move_fb_gear").illuminated = powered && motion.gear < 0.05f;
        model.getBone("move_fb_warn").illuminated = AlertDisplay.lamp(plane) || powered && plane.getMaxEnergy() > 0 && (double)plane.getEnergy() < (double)plane.getMaxEnergy() * 0.15;
        for (String seat : plane.isSu24() || plane.isSu34() ? PAIR : SINGLE) {
            model.getBone("move_fb_stick_" + seat).rotation.rotateX(GripPose.pitch(motion.stickX)).rotateZ(GripPose.turn(motion.stickZ));
            model.getBone("move_fb_power_" + seat).rotation.rotateX(GripPose.throttle(motion.throttle));
            for (int side = -1; side <= 1; side += 2) {
                BoneState pedal = model.getBone("move_fb_pedal_" + seat + side);
                pedal.rotation.rotateX(.16f + .15f * (side * motion.turn + motion.brake));
                pedal.z += .38f * side * motion.turn;
            }
        }
    }

    private static FlightPlane local() {
        var player = Minecraft.getInstance().player;
        if (player == null || !(player.getVehicle() instanceof FlightPlane plane)
                || plane.isWreck() || FlightMap.tracking(plane)) return null;
        return plane;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        FlightPlane plane = local();
        WingMonitor.tick(plane);
        routeNotice(plane);
        AlertDisplay.tick(plane);
        boolean active = plane != null && Minecraft.getInstance().screen == null;
        if (plane == null) {
            expanded = false;
            lastPlane = -1;
        }
        if(Minecraft.getInstance().player==null || Minecraft.getInstance().player.getVehicle()!=receiver){
            receiver=null;dots=java.util.List.of();
        }
        while(CONSOLE.consumeClick())if(active)Minecraft.getInstance().setScreen(new StationScreen(plane,false));
        while(RACKS.consumeClick())if(active)Minecraft.getInstance().setScreen(new StationScreen(plane,true));
        while(CYCLE.consumeClick())if(active && plane.isSu24() && plane.getSeatIndex(Minecraft.getInstance().player)==0)
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FlightLink.Cycle(plane.getId()));
        while(CONTROLS.consumeClick()) if(active)Minecraft.getInstance().setScreen(new CabinControls(plane));
        while (EXPAND.consumeClick()) if (active) expanded = !expanded;
        while (ZOOM.consumeClick()) if (active) {
            range = FlightScale.next(range);
            lastFrame = -1;
        }
        while (NORTH.consumeClick()) if (active) {
            north = !north;
            lastFrame = -1;
        }
    }

    private static void refresh(FlightPlane plane) {
        Minecraft mc = Minecraft.getInstance();
        if (texture == null || mc.getTextureManager().getTexture(id) != texture) {
            java.util.Arrays.fill(previous,-1);
            texture = new DynamicTexture(PanelPixels.SIZE, PanelPixels.SIZE, true);
            id = mc.getTextureManager().register("move_fb_displays", texture);
            lastFrame = -1;
        }
        if (lastFrame == plane.tickCount && lastPlane == plane.getId() && lastSeat==seat(plane)) {
            return;
        }
        canvas.advance(lastPlane==plane.getId() && lastFrame>=0 ? plane.tickCount-lastFrame : -1,
                FlightScale.knots(plane.getAbsoluteSpeed()),plane.getPower());
        lastFrame = plane.tickCount;
        lastPlane = plane.getId();
        lastSeat=seat(plane);
        float yaw = plane.getYRot();
        canvas.russian="ru_ru".equals(mc.getLanguageManager().getSelected());
        int knots=FlightScale.knots(plane.getAbsoluteSpeed());
        canvas.draw(plane.tickCount, yaw + 180.0f, plane.getXRot(), plane.getRoll(), knots, (int)Math.round(plane.getY()), 20.0 * plane.getDeltaMovement().y, plane.getPower(), plane.getMaxEnergy() > 0 ? (double)plane.getEnergy() / (double)plane.getMaxEnergy() : -1.0, plane.getSynchedGearRot(), range, north);
        for(var dot:dots(plane)){
            double dx=dot.x()-plane.getX(),dz=dot.z()-plane.getZ();
            if(FlightScale.visible(dot.kind(),dx,dz))
                canvas.contact(dx,dz,north?180f:yaw,range,dot.kind());
        }
        canvas.instruments(layout(plane),knots,
            (int)Math.round(plane.getY()),plane.getPower(),
            plane.getMaxEnergy()>0?(double)plane.getEnergy()/plane.getMaxEnergy():0,analog,false);
        var wp=FlightMap.route(plane);
        double dx=wp==null?0:wp.getX()+.5-plane.getX(), dz=wp==null?0:wp.getZ()+.5-plane.getZ();
        canvas.station(lastSeat,new Stations.Data(plane.damage(),CrashEffects.faults(plane),
            Stations.heading(yaw+180),Stations.bearing(dx,dz),wp==null?-1:(int)Math.round(Math.hypot(dx,dz)),
            ammo(plane,0),ammo(plane,1),plane.isMig()?-1:ammo(plane,2),plane.getWeaponIndex(0)),night);
        Atmosphere.lights(plane).boot(canvas.pixels);
        var pixels = texture.getPixels();
        boolean changed=false;
        // HUD blits use logical UVs. The model samples the same normalized regions.
        for (int n = 0; n < canvas.pixels.length; n++) {
            int rgb = PanelPixels.dim(canvas.pixels[n],brightness);
            if(previous[n]==rgb)continue;
            previous[n]=rgb;
            changed=true;
            pixels.setPixelRGBA(n % PanelPixels.SIZE, n / PanelPixels.SIZE, 0xFF000000 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | rgb >> 16);
        }
        if(!changed)return;
        texture.upload();
        texture.setFilter(false, false);
    }

    static void render(FlightPlane plane, VehicleModelInstance model, PoseStack poseStack, MultiBufferSource multiBufferSource) {
        if (plane != Cockpit.local()) {
            return;
        }
        BoneState display = model.getBone("move_fb_displays");
        if (display == null) {
            return;
        }
        Cockpit.refresh(plane);
        display.visible = true;
        try {
            model.renderSingleBonePass(poseStack, model.getIndex("move_fb_displays"), multiBufferSource.getBuffer(RenderType.entityCutoutNoCull(id)), 0xF000F0, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f, true, false);
        }
        finally {
            display.visible = false;
        }
    }

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void vision(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.screen!=null || mc.player==null || !(mc.player.getVehicle() instanceof FlightPlane p)
                || p.getSeatIndex(mc.player)!=0 || p.strain()==0)return;
        var gui=event.getGuiGraphics();
        int w=gui.guiWidth(),h=gui.guiHeight(),s=p.strain();
        int alpha=p.blackout()?255:Math.max(0,s-35)*3;
        gui.fill(0,0,w,h,alpha<<24);
        for(int i=0;i<8;i++){
            int x=w*i/22,y=h*i/22,dx=w*(i+1)/22,dy=h*(i+1)/22;
            int shade=(s*(8-i)/4)<<24;
            gui.fill(x,y,w-x,dy,shade);
            gui.fill(x,h-dy,w-x,h-y,shade);
            gui.fill(x,dy,dx,h-dy,shade);
            gui.fill(w-dx,dy,w-x,h-dy,shade);
        }
        if(s>=30 && !mc.options.hideGui){
            var msg=net.minecraft.network.chat.Component.translatable(p.blackout()?"flightblocks.g.out":"flightblocks.g.ease");
            gui.drawCenteredString(mc.font,msg,w/2,h*3/4,p.blackout()?0xffa7aeb3:0xffffb552);
        }
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post post) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.options.hideGui) {
            return;
        }
        FlightPlane plane = Cockpit.local();
        if (plane == null) {
            return;
        }
        GuiGraphics gui = post.getGuiGraphics();
        AirMarkerHud.render(gui, mc.player, plane, post.getPartialTick().getGameTimeDeltaPartialTick(false));
        FlightHud.draw(gui,plane,post.getPartialTick().getGameTimeDeltaPartialTick(false),strip);
        AlertDisplay.draw(gui,plane);
        WingMonitor.draw(gui,plane,post.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (!expanded) return;
        Cockpit.refresh(plane);
        int n = Math.min(gui.guiWidth() - 16, Math.min(450, gui.guiHeight() * 2));
        int n2 = n / 4;
        int n3 = (gui.guiWidth() - n) / 2;
        int n4 = gui.guiHeight() - n2 - 33;
        gui.fill(n3 - 3, n4 - 3, n3 + n + 3, n4 + n2 + 3, -452718824);
        gui.blit(id, n3, n4, n, n2, 0.0f, 0.0f, 256, 64, 256, 256);
        gui.blit(id, n3 + n2, n4 - n2 * 13 / 16, 2 * n2, n2 * 13 / 16, 0.0f, 64.0f, 128, 52, 256, 256);
    }
}
