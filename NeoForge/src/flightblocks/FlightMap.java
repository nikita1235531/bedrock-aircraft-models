package flightblocks;

import com.atsuishio.superbwarfare.entity.projectile.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.*;
import com.atsuishio.superbwarfare.event.ClientEventHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid="flightblocks", value=Dist.CLIENT)
public final class FlightMap extends Screen {
    static final KeyMapping HANGAR = new KeyMapping("key.flightblocks.hangar", GLFW.GLFW_KEY_H, "key.categories.flightblocks");
    static final KeyMapping FOLD = new KeyMapping("key.flightblocks.fold", GLFW.GLFW_KEY_K, "key.categories.flightblocks");
    static final KeyMapping KEY = new KeyMapping("key.flightblocks.map", GLFW.GLFW_KEY_J, "key.categories.flightblocks");
    static final KeyMapping RELEASE = new KeyMapping("key.flightblocks.release",GLFW.GLFW_KEY_BACKSLASH,"key.categories.flightblocks");
    private static FlightPlane armed;
    private static long armedAt;
    private static Entity follow;

    static void offerRelease(FlightPlane plane,Entity shown,long start) {
        Minecraft mc=Minecraft.getInstance();
        if(plane!=armed || active() || mc.screen!=null || start<armedAt || shown.isRemoved()
                || plane.isWreck() || plane.level().getGameTime()-start>18)return;
        if(shown instanceof StormEntity && shown.tickCount<3)return; // Wait for AMW handoff.
        armed=null;
        begin(mc,plane,shown,true);
    }

    private static final ViewStream stream=new ViewStream();
    private static boolean waitingRelease;
    // Render-only stand-in for a distant AMW object. Never add it to the client level.
    private static Entity image;
    private static FlightLink.ViewSample telemetry;

    private static void begin(Minecraft mc,FlightPlane plane,Entity entity,boolean release){
        subscribe(mc,plane,entity.getId(),entity,release);
    }
    private static void subscribe(Minecraft mc,FlightPlane plane,int id,Entity local,boolean release){
        if(!active())previous=mc.options.getCameraType();
        armed=null;
        telemetry=null;
        stream.start(id,local==null || storm(local) || local instanceof AmwInterceptor,plane.level().getGameTime());
        image=null;
        source=plane;
        follow=null;
        waitingRelease=release;
        ready=false;
        waiting=0;
        if(local!=null)attach(local);
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FlightLink.Select(id));
    }
    private static void attach(Entity entity){
        follow=entity;
        rig.follow(entity);
        if(waitingRelease)rig.departure(source,entity);
        waitingRelease=false;
    }
    static void transfer(FlightLink.Transfer msg){
        var mc=Minecraft.getInstance();
        if(mc.player==null || !(mc.player.getVehicle() instanceof FlightPlane plane)
                || plane.getId()!=msg.plane() || plane.isWreck())return;
        if(active() ? !stream.matches(msg.original()) : armed!=plane || mc.screen!=null)return;
        subscribe(mc,plane,msg.replacement(),mc.level.getEntity(msg.replacement()),true);
    }
    static void sampleCamera(FlightLink.ViewSample sample){
        var mc=Minecraft.getInstance();
        if(mc.level==null || !stream.receive(sample.id(),mc.level.getGameTime()) || source.level()!=mc.level)return;
        if(sample.age()<0){stop(mc);return;}
        telemetry=sample;
        Entity local=mc.level.getEntity(sample.id());
        if(image==null && local!=null && !local.isRemoved() && source.distanceToSqr(local)<96*96
                && local.position().distanceToSqr(sample.pos())<16*16){
            if(follow==null)attach(local);
            else follow=local;
            return;
        }
        boolean first=image==null;
        if(first)image=switch(sample.kind()){
            case 5 -> FlightBlocks.R77.get().create(mc.level);
            case 6 -> FlightBlocks.R60.get().create(mc.level);
            case 1 -> FlightBlocks.R27.get().create(mc.level);
            case 2 -> FlightBlocks.R73.get().create(mc.level);
            default -> new StormEntity(FlightBlocks.STORM.get(),mc.level);
        };
        if(image==null){stop(mc);return;}
        image.setOldPosAndRot();
        image.setDeltaMovement(first?Vec3.ZERO:sample.pos().subtract(image.position()));
        image.setPos(sample.pos());
        image.setYRot(sample.yaw());
        image.setXRot(sample.pitch());
        image.tickCount=sample.age();
        if(first || image.getDeltaMovement().lengthSqr()>32*32)image.setOldPosAndRot();
        if(follow==null)attach(image);
        else follow=image;
    }

    static boolean replaced(Entity e){return ready && image!=null && follow==image && e!=image && stream.matches(e.getId());}
    static FlightPlane cameraSource() { return source; }
    static boolean surrogate(Entity e){return e==image && image!=null;}

    @SubscribeEvent public static void drawRemote(net.neoforged.neoforge.client.event.RenderLevelStageEvent event){
        if(!ready || image==null || follow!=image ||
            event.getStage()!=net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        var mc=Minecraft.getInstance();
        if(mc.level!=image.level())return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var offset=new Vec3(image.xOld,image.yOld,image.zOld).lerp(image.position(),partial)
            .subtract(event.getCamera().getPosition());
        var stack=event.getPoseStack();
        stack.pushPose();
        try{
            stack.translate(offset.x,offset.y,offset.z);
            var buffers=mc.renderBuffers().bufferSource();
            mc.getEntityRenderDispatcher().getRenderer(image).render(image,image.getYRot(),partial,stack,buffers,
                net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level,image.blockPosition()));
            buffers.endBatch();
        }finally{stack.popPose();}
    }
    private static Entity selectedContact;
    private static int selectedContactId = -1;
    private static FlightPlane selectedPlane;
    private final List<Entity> hostile=new ArrayList<>();

    private static void unselect(){
        if(selectedContact!=null && ClientEventHandler.lockingEntityVehicle==selectedContact)
            ClientEventHandler.lockingEntityVehicle=null;
        var mc=Minecraft.getInstance();
        if(selectedContactId>=0 && mc.getConnection()!=null && mc.player!=null && mc.player.getVehicle()==selectedPlane)
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FlightLink.Contact(-1));
        selectedContact=null;
        selectedContactId=-1;
        selectedPlane=null;
    }

    private static void syncSelection(FlightPlane plane, Minecraft mc) {
        if (selectedContactId < 0) return;
        if (plane == null || plane != selectedPlane || plane.getFirstPassenger() != mc.player) {
            unselect();
            return;
        }
        Entity loaded = plane.level().getEntity(selectedContactId);
        boolean available = loaded != null ? MapContact.enemy(plane, loaded)
            : Cockpit.dots(plane).stream().anyMatch(dot -> dot.id() == selectedContactId && dot.selectable());
        if (!available) {
            unselect();
            return;
        }
        boolean airWeapon = AirTargets.restricted(mc.player);
        if (selectedContact != null && ClientEventHandler.lockingEntityVehicle == selectedContact
                && (loaded != selectedContact || !airWeapon)) {
            ClientEventHandler.lockingEntityVehicle = null;
        }
        selectedContact = loaded;
        if (selectedContact != null && airWeapon) {
            ClientEventHandler.lockingEntityVehicle = selectedContact;
        }
    }

    private void toggleContact(int id) {
        boolean clear = selectedContactId == id;
        unselect();
        followSelectedContact = !clear;
        if (clear) return;
        selectedContactId = id;
        selectedPlane = plane;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FlightLink.Contact(id));
        syncSelection(plane, minecraft);
    }

    private Entity iconAt(double x,double y){
        Entity pick=null;
        double best=81;
        for(var e:hostile){
            double d=Math.pow(mx(e)-x,2)+Math.pow(my(e)-y,2);
            if(d<best && inside(mx(e),my(e)) && MapContact.enemy(plane,e)){pick=e;best=d;}
        }
        return pick;
    }

    private static FlightPlane source;
    private static CameraType previous;
    private static boolean ready;
    private static int waiting;
    private static boolean loaded(Vec3 pos){
        if(!Double.isFinite(pos.x)||!Double.isFinite(pos.y)||!Double.isFinite(pos.z))return false;
        var level=Minecraft.getInstance().level;
        if(level==null)return false;
        var block=BlockPos.containing(pos);
        return level.getChunkSource().getChunk(block.getX()>>4,block.getZ()>>4,
            net.minecraft.world.level.chunk.status.ChunkStatus.FULL,false)!=null;
    }
    private static void updateView(Minecraft mc){
        // Keep the subscription alive while rendering the original view.
        boolean wasReady=ready;
        if(follow!=null && !follow.isRemoved() && loaded(follow.position())){
            rig.update(follow,0f);
            ready=loaded(rig.eye);
        }else ready=false;
        // Don't jump back to the cockpit at every chunk boundary.
        if(!ready && follow!=null && !follow.isRemoved() && stream.bridgeGap(wasReady,waiting)){
            waiting++;
            ready=true;
            return;
        }
        if(ready){
            waiting=0;
            if(!wasReady){
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                rig.hint();
            }
        }else{
            if(wasReady && previous!=null)mc.options.setCameraType(previous);
            if(++waiting>=60){
                stop(mc);
                mc.player.displayClientMessage(Component.translatable("flightblocks.camera.timeout"),true);
            }
        }
    }
    private final FlightPlane plane;
    private final List<Entity> contacts = new ArrayList<>();
    private int size, left, top, refresh;
    private double centerX,centerZ;
    private static final int ROW=MapPanel.ROW;
    private static final net.minecraft.resources.ResourceLocation SEQUENCE =
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("flightblocks","textures/gui/storm_sequence.png");
    private final ModelCard preview=new ModelCard();
    private ru.player.cruisemissiles.client.gui.TabletTerrainMap terrain;
    private boolean flat;
    private boolean enemyTab;
    private String previewType;
    private List<Scope.Dot> enemies=List.of(), remoteOwn=List.of(), remoteIcons=List.of();
    private int ownCount(){return contacts.size()+remoteOwn.size();}
    private double distance(Scope.Dot dot){
        return Math.hypot(dot.x()-plane.getX(),dot.z()-plane.getZ());
    }
    private int count(){return enemyTab?enemies.size():ownCount();}
    private int tabTop(){return top+layout.start()-17;}
    private String selectedType(){
        if(friendly!=null)return "storm_shadow";
        if(previewType!=null)return previewType;
        String id=plane.getGunName(0);
        if(id!=null && plane.stores().contains(id))return id;
        return plane.isSu24()?"storm_shadow":"r27";
    }
    private int filter;
    private final java.util.Map<Integer,Presentation.Track> tracks=new java.util.HashMap<>();
    private final Presentation.Boxes boxes=new Presentation.Boxes();
    private static final class Label {
        int x,y,color,count;
        String type;
    }
    private final Label[] labels=new Label[48];
    private int used;
    private void drawLabel(GuiGraphics g,int x,int y,String type,int color){
        if(type==null)return;
        for(int i=0;i<used;i++){
            Label l=labels[i];
            if(Math.abs(x-l.x)<16 && Math.abs(y-l.y)<13 && color==l.color){
                l.count++;
                if(!type.equals(l.type))l.type=null;
                return;
            }
        }
        if(used==labels.length)return;
        if(labels[used]==null)labels[used]=new Label();
        Label l=labels[used++];
        l.x=x;l.y=y;l.color=color;l.type=type;l.count=1;
    }
    private void flushLabels(GuiGraphics g){
        boxes.clear();
        for(int i=0;i<used;i++){
            Label l=labels[i];
            String text=l.type==null?"":Component.translatable("entity.flightblocks."+l.type).getString();
            if(l.count>1)text+=" ×"+l.count;
            int w=font.width(text)+6;
            int x=l.x+9+w<=left+size?l.x+9:l.x-9-w;
            if(x<left)continue;
            int y=boxes.place(x,l.y-top-6,w,12,size);
            if(y<0)continue;
            g.fill(x,top+y,x+w,top+y+12,0xdf101724);
            g.drawString(font,text,x+3,top+y+2,l.color);
        }
    }
    private void drawRemote(GuiGraphics g){
        for(var dot:remoteIcons){
            if(dot.id()==plane.getId() || !FlightScale.visible(dot.kind(),
                    dot.x()-plane.getX(),dot.z()-plane.getZ()))continue;
            Entity e=plane.level().getEntity(dot.id());
            if (e != null && (contacts.contains(e) || hostile.contains(e))) continue;
            var track = sampleTrack(dot);
            double dx=track.x-centerX,dz=track.z-centerZ;
            double scale=MapPanel.edgeScale(dx,dz,radius);
            int x = Math.clamp(left + project(dx * scale), left + 4, left + size - 5);
            int y = Math.clamp(top + project(dz * scale), top + 4, top + size - 5);
            if(scale<1) {
                if(Math.abs(dx)>Math.abs(dz)) {
                    int edge=dx>0?left+size-2:left;
                    g.fill(edge,y-4,edge+2,y+5,0xffffffff);
                } else {
                    int edge=dz>0?top+size-2:top;
                    g.fill(x-4,edge,x+5,edge+2,0xffffffff);
                }
            }
            if(dot.kind()==0) {
                int tint=dot.selectable()?0xffff8461:0xff87d9ef;
                g.fill(x-4,y-4,x+5,y+5,0x99121b29);
                g.fill(x-1,y-4,x+2,y+5,tint);
                g.fill(x-4,y-1,x+5,y+1,tint);
                g.fill(x-2,y+3,x+3,y+4,tint);
            } else if(dot.kind()<0){
                g.fill(x-4,y-4,x+5,y+5,0xff101724);
                g.renderOutline(x-4,y-4,9,9,contactColor(FlightScale.label(dot.kind())));
            }
            else for(int j=-4;j<=4;j++){
                int w=4-Math.abs(j);
                g.fill(x-w,y+j,x+w+1,y+j+1,0xffff5140);
            }
            if (dot.id() == selectedContactId) g.renderOutline(x-7,y-7,15,15,0xffffed8c);
            if(dot.kind()!=0){
                String label=FlightScale.label(dot.kind());
                drawLabel(g,x,y,label,dot.kind()<0?contactColor(label):0xffffaaa0);
            }
        }
    }

    private boolean cardAt(double x,double y){
        return layout.card()>0 && inPanel(x,y) && y<top+layout.card();
    }
    private void updateTerrain(){
        if(terrain!=null && minecraft.level!=null && !flat){
            ru.player.cruisemissiles.client.gui.TabletTerrainMap.setMapOpen(true);
            terrain.tick(minecraft.level,size,size,centerX,centerZ,2*radius/size,true);
        }
    }
    private MapPanel layout;
    private int panel, panelWidth, first, rows;
    private static final int GRID=144;
    private net.minecraft.client.renderer.texture.DynamicTexture map;
    private net.minecraft.resources.ResourceLocation texture;
    private double radius=128,goal=128,panX,panZ,originX,originZ,extent;
    private long lastFrame;
    private float partialFrame;
    private boolean dragging,moved;
    private static BlockPos marked;
    private static java.util.UUID markedPlane;
    private double downX,downY;
    private static MapPin pin;
    private static int pinSerial;
    private static boolean heightFailed,navPin;
    static BlockPos route(FlightPlane plane){
        if(plane.waypoint()!=null)return plane.waypoint();
        return pin!=null && plane.getUUID().equals(markedPlane)?new BlockPos(pin.x(),pin.y()==null?0:pin.y(),pin.z()):null;
    }
    private MapPin mapPin(double x,double y){
        return new MapPin(MapPixels.world(x-left,size,centerX,radius),
                          MapPixels.world(y-top,size,centerZ,radius));
    }
    private static void forget(){
        if(marked!=null && marked.equals(ClientEventHandler.missileLockingPos))ClientEventHandler.missileLockingPos=null;
        marked=null;markedPlane=null;pin=null;pinSerial++;heightFailed=false;navPin=false;
    }
    private static BlockPos surfacePoint(net.minecraft.client.multiplayer.ClientLevel level, MapPin point) {
        if (level == null) return null;
        if(!level.hasChunkAt(new BlockPos(point.x(),0,point.z())))return null;
        int surface=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,point.x(),point.z());
        int y = surface - 1;
        if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) return null;
        return new BlockPos(point.x(), y, point.z());
    }

    private void mark(double x,double y){
        if (!inside(x,y) || minecraft.level == null) return;
        MapPin clicked = mapPin(x,y);
        if (!validPin(clicked)) return;
        savePin(plane,clicked, surfacePoint(minecraft.level,clicked));
    }

    static void savePin(FlightPlane plane, MapPin location, BlockPos block) {
        forget();
        var crew=Minecraft.getInstance().player;
        if(crew==null || crew.getVehicle()!=plane)return;
        navPin=plane.navigator(crew);
        if(block==null){
            pin=location;
            markedPlane=plane.getUUID();
            if(!navPin && plane.stormSelected(crew))ClientEventHandler.missileLockingPos=null;
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new FlightLink.Surface(plane.getId(),pinSerial,pin.x(),pin.z()));
        }else if(navPin){
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new FlightLink.Nav(plane.getId(),block.getX(),block.getY(),block.getZ(),false));
        }else{
            pin=new MapPin(block.getX(),block.getY(),block.getZ());
            markedPlane=plane.getUUID();
            marked=block;
            ClientEventHandler.missileLockingPos=block;
            if(plane.stormSelected(crew))clearOldSelection();
        }
    }

    static void height(FlightLink.Height response){
        var player=Minecraft.getInstance().player;
        if(player==null || !(player.getVehicle() instanceof FlightPlane plane) || plane.getId()!=response.plane()
                || !plane.getUUID().equals(markedPlane) || pin==null || navPin!=plane.navigator(player)
                || !pin.matches(pinSerial,response.serial(),response.x(),response.z()))return;
        if(plane.level().isOutsideBuildHeight(response.y())){
            heightFailed=true;
            player.displayClientMessage(Component.translatable("flightblocks.map.no_height"),true);
            return;
        }
        var block=new BlockPos(pin.x(),response.y(),pin.z());
        savePin(plane,pin,block);
        player.displayClientMessage(Component.translatable("flightblocks.map.pin_coordinates",block.toShortString()),true);
    }

    static MapPin currentPin(FlightPlane plane){
        return plane.getUUID().equals(markedPlane)?pin:null;
    }

    private static void clearOldSelection() {
        ClientEventHandler.lockingPosVehicle=null;
        ClientEventHandler.lockingEntityVehicle=null;
    }

    public static boolean exteriorSound(Entity plane) {
        Minecraft mc=Minecraft.getInstance();
        return plane instanceof FlightPlane && mc.player!=null && mc.player.getVehicle()==plane
            && !active() && !mc.options.getCameraType().isFirstPerson();
    }

    boolean isOpenFor(Entity vehicle) {
        return vehicle == plane && !plane.isRemoved();
    }

    private boolean validPin(MapPin point) {
        var level = minecraft.level;
        if (level == null || !level.getWorldBorder().isWithinBounds(new BlockPos(point.x(),0,point.z()))) return false;
        return point.y() == null || (point.y() >= level.getMinBuildHeight() && point.y() < level.getMaxBuildHeight());
    }

    boolean setCoordinatePin(MapPin point) {
        if (minecraft.player == null || !isOpenFor(minecraft.player.getVehicle()) || !validPin(point)) return false;
        BlockPos block = point.y() == null ? surfacePoint(minecraft.level,point) : new BlockPos(point.x(),point.y(),point.z());
        savePin(plane,point,block);
        followSelectedContact = false;
        dragX=panX=point.x()+.5-plane.getX();
        dragZ=panZ=point.z()+.5-plane.getZ();
        return true;
    }
    private double dragX,dragZ;
    private boolean followSelectedContact = true;

    private Presentation.Track sampleTrack(Scope.Dot dot) {
        var track = tracks.computeIfAbsent(dot.id(), key -> new Presentation.Track());
        if (track.time != lastFrame) track.sample(dot.x(), dot.z(), lastFrame);
        return track;
    }

    private boolean followingContact() {
        if(!followSelectedContact || selectedPlane!=plane || selectedContactId<0)return false;
        for(var dot:remoteIcons)if(dot.id()==selectedContactId)return dot.selectable();
        return selectedContact!=null && Presentation.show(filter,
                selectedContact instanceof com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity ? 0 : 1);
    }

    private void updateFollow(Vec3 planePosition, float partial) {
        if (!followingContact()) return;
        Entity target = plane.level().getEntity(selectedContactId);
        if (target != null && target == selectedContact && !target.isRemoved()) {
            Vec3 position = target.getPosition(partial);
            dragX = position.x - planePosition.x;
            dragZ = position.z - planePosition.z;
            return;
        }
        // Server-only contacts share interpolation with their rendered markers.
        for (Scope.Dot dot : Cockpit.dots(plane)) {
            if (dot.id() == selectedContactId && dot.selectable()) {
                var track = sampleTrack(dot);
                dragX = track.x - planePosition.x;
                dragZ = track.z - planePosition.z;
                return;
            }
        }
    }
    private int hovered=-1;
    private double highlight;

    private FlightMap(FlightPlane plane) {
        super(Component.translatable("flightblocks.map.title"));
        this.plane=plane;
    }
    @Override public boolean isPauseScreen(){return false;}

    static boolean hasCameraFocus(Entity entity) {
        return ready && follow==entity && rig.focus!=null;
    }

    static Vec3 shift(Entity e,float partial){
        if(!hasCameraFocus(e))return Vec3.ZERO;
        return rig.focus.subtract(new Vec3(e.xOld,e.yOld,e.zOld).lerp(e.position(),partial));
    }
    static boolean active(){return stream.active();}
    static boolean tracking(FlightPlane p) {
        return ready && source==p && follow!=null && !follow.isRemoved() && p.level()==follow.level();
    }
    private static final ViewRig rig=new ViewRig();
    static Vec3 camera(float partial){rig.update(follow,partial);return rig.eye;}
    static Vec2 rotation(float partial){rig.update(follow,partial);return rig.angles;}
    @SubscribeEvent public static void wheel(net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent ev){
        if(ready && Minecraft.getInstance().screen==null){rig.zoom(ev.getScrollDeltaY());ev.setCanceled(true);}
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST) public static void fov(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov ev){
        if(ready)ev.setFOV(rig.fov());
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void steady(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles ev){
        if(!ready || rig.eye==null)return;
        ev.setYaw(rig.angles.x);ev.setPitch(rig.angles.y);ev.setRoll(0);
    }
    @SubscribeEvent public static void resetView(net.neoforged.neoforge.client.event.InputEvent.Key ev){
        if(ready && Minecraft.getInstance().screen==null && ev.getAction()==GLFW.GLFW_PRESS && ev.getKey()==GLFW.GLFW_KEY_R)rig.reset(follow);
    }
    @SubscribeEvent public static void hud(net.neoforged.neoforge.client.event.RenderGuiEvent.Post ev){
        var mc=Minecraft.getInstance();
        if(mc.screen!=null || mc.options.hideGui)return;
        var g=ev.getGuiGraphics();
        if(!active()){
            if(mc.player!=null && mc.player.getVehicle() instanceof FlightPlane p && !p.onGround() && !p.isWreck()){
                var loads=p.loads;
                String fault=loads.spin*loads.spin>.04?"spin":loads.stall>.32?"stall":
                    p.tailGone() || WingDamage.jammed(p.wings(),0) || WingDamage.jammed(p.wings(),1)?"jam":null;
                var text=Component.literal(String.format(java.util.Locale.ROOT,"%.1f G",loads.g));
                if(fault!=null)text.append("  ").append(Component.translatable("flightblocks.flight."+fault));
                g.drawString(mc.font,text,8,g.guiHeight()-42,fault==null?0xffadede1:0xffff854a);
            }
            return;
        }
        if(ready && telemetry!=null){
            var info=Component.translatable("flightblocks.camera.data",Math.round(telemetry.speed()),
                    Math.round(telemetry.pos().y),Math.round(telemetry.distance()));
            int width=mc.font.width(info)/2+7,x=g.guiWidth()/2;
            g.fill(x-width,34,x+width,50,0xd8091c28);
            g.drawCenteredString(mc.font,info,x,38,0xff9cf3e7);
        }
        if(ready && !rig.show())return;
        var label=!ready ? Component.translatable("flightblocks.camera.loading") : Component.translatable("flightblocks.camera."+rig.mode.name().toLowerCase(java.util.Locale.ROOT))
            .append("   ·   F5   /   R   /   J");
        int cx=g.guiWidth()/2,half=mc.font.width(label)/2+8;
        g.fill(cx-half,12,cx+half,31,0xd8091c28);
        g.drawCenteredString(mc.font,label,cx,18,0xff9cf3e7);
    }

    private static void stop(Minecraft mc) {
        if(mc.getConnection()!=null)net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FlightLink.Select(-1));
        RemoteView.clear();
        if(previous!=null)mc.options.setCameraType(previous);
        ready=false;waiting=0;follow=null;source=null;previous=null;stream.clear();image=null;waitingRelease=false;
    }

    @SubscribeEvent public static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();
        FlightPlane p=mc.player!=null && mc.player.getVehicle() instanceof FlightPlane v ? v:null;
        if(armed!=null && (armed!=p || p.isWreck()))armed=null;
        while(RELEASE.consumeClick()){
            if(p==null || p.isWreck() || mc.screen!=null)continue;
            if(active()){stop(mc);continue;}
            if(armed==p)armed=null;
            else{
                armed=p;
                armedAt=p.level().getGameTime();
            }
            mc.player.displayClientMessage(Component.translatable(armed==null?
                "flightblocks.release.off":"flightblocks.release.wait"),true);
        }
        FlightTerrain.tick(mc,p);
        VoiceOverlay.resetIfNeeded(p);
        syncSelection(p,mc);
        while (PlaneView.SHOT.consumeClick()) {
            if (p != null && mc.screen == null && !active()) p.view().cycle();
        }
        while(HANGAR.consumeClick())if(mc.player!=null && mc.screen==null && !active())mc.setScreen(new HangarScreen());
        while(FOLD.consumeClick())if(p!=null && mc.screen==null && p.getType()==FlightBlocks.FLANKER.get())
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FlightLink.Fold(p.getId()));
        if(pin!=null && (p==null || !p.getUUID().equals(markedPlane)))forget();
        if (pin != null && p!=null && navPin!=p.navigator(mc.player))forget();
        if (pin != null && pin.y() == null && p != null) {
            BlockPos resolved = surfacePoint(mc.level, pin);
            if (resolved != null) savePin(p, pin, resolved);
        }
        if (pin != null && pin.y() != null && p != null && p.stormSelected(mc.player)
                && !java.util.Objects.equals(marked,ClientEventHandler.missileLockingPos)) {
            marked = new BlockPos(pin.x(), pin.y(), pin.z());
            ClientEventHandler.missileLockingPos = marked;
        }
        if (marked!=null && p!=null && p.stormSelected(mc.player)) clearOldSelection();
        if(active()){
            if(p==null || source!=p || p.isWreck() || p.level()!=mc.level
                    || stream.lost(follow==null || follow.isRemoved(),p.level().getGameTime()))stop(mc);
            else updateView(mc);
        }
        if(ready && mc.options.getCameraType()!=CameraType.THIRD_PERSON_BACK){
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            if (Screen.hasControlDown()) {
                if(rig.mode==ViewRig.Mode.CINEMA)rig.mode=ViewRig.Mode.FIXED;
                else rig.cinema();
                rig.hint();
            } else rig.cycle(follow);
        }
        if(mc.screen instanceof FlightMap map && map.plane!=p)map.onClose();
        while(KEY.consumeClick()){
            if(p==null || mc.screen!=null)continue;
            if(active())stop(mc);
            else {
                var screen=new FlightMap(p);
                mc.setScreen(Screen.hasShiftDown()?new TabletView(screen,p):screen);
            }
        }
    }

    @Override protected void init(){
        panelWidth=Math.clamp(width/3,108,162);
        size=Math.max(48,Math.min(width-panelWidth-24,height-58));
        left=(width-size-panelWidth-8)/2;top=25;panel=left+size+8;
        layout=MapPanel.layout(size,panelWidth,true);
        rows=layout.rows();
        centerX=plane.getX()+panX;centerZ=plane.getZ()+panZ;
        if(terrain==null)terrain=new ru.player.cruisemissiles.client.gui.TabletTerrainMap();
        updateTerrain();
        if(map==null){
            map=new net.minecraft.client.renderer.texture.DynamicTexture(GRID,GRID,false);
            texture=minecraft.getTextureManager().register("flightblocks_map",map);
        }
        sample();
        if(flat)rebuild();
    }
    @Override public void tick(){
        updateTerrain();
        if(++refresh%2==0)sample();
        if(flat && (refresh%15==0 || Math.abs(centerX-originX)+radius>extent || Math.abs(centerZ-originZ)+radius>extent || radius<extent*.42))rebuild();
    }
    private void sample(){
        var level=minecraft.level;
        enemies=remoteOwn=remoteIcons=List.of();
        contacts.clear();
        hostile.clear();
        if(level==null)return;

        for(Entity e:level.entitiesForRendering()){
            if(e.isRemoved())continue;
            // Aircraft use the shared scope snapshot, including beyond render distance.
            if(e instanceof com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity)continue;
            if(MapContact.enemy(plane,e)){hostile.add(e);continue;}
            String marker=StormEntity.marker(e);
            if(marker!=null && marker.startsWith("flightblocks/"+plane.getUUID()+"/")){contacts.add(e);continue;}
            if (e instanceof AmwInterceptor flight) {
                if (flight.belongsTo(plane)) contacts.add(flight);
                continue;
            }
            if(!(e instanceof Projectile p))continue;
            if(!(p instanceof Agm65Entity || p instanceof SmallRocketEntity || p.getType()==FlightBlocks.STORM.get()))continue;
            Entity owner=p.getOwner();
            if(owner==plane || owner==minecraft.player || (owner!=null && owner.getVehicle()==plane))contacts.add(p);
        }
        if(friendly!=null && (!storm(friendly) || !contacts.contains(friendly)))friendly=null;
        contacts.sort(Comparator.comparingInt(Entity::getId));
        var ownIds=new java.util.HashSet<Integer>();
        for(Entity e:contacts)ownIds.add(e.getId());
        var localForeign=new ArrayList<Scope.Dot>();
        for(Entity e:hostile){
            String type=contactType(e);
            if(type==null || !e.isAlive())continue;
            int kind=switch(type){case "r77"->5;case "r60"->6;case "r27"->1;case "r73"->2;case "amw_missile"->4;default->3;};
            var dot=new Scope.Dot(e.getId(),kind,(int)Math.round(e.getX()),(int)Math.round(e.getZ()));
            if(distance(dot)<=FlightScale.STORES)localForeign.add(dot);
        }
        var snapshot=Cockpit.dots(plane).stream().filter(d->distance(d)<=FlightScale.STORES).toList();
        var merged=MapRows.merge(snapshot,ownIds,localForeign,Scope.Dot::id,Scope.Dot::kind,
                Comparator.comparingDouble(this::distance));
        enemies=merged.foreign();
        remoteOwn=merged.remoteOwn();
        // Keep icons and rows on the same snapshot between UI ticks.
        var icons=new ArrayList<Scope.Dot>();
        for(var dot:snapshot)if(dot.kind()==0)icons.add(dot);
        icons.addAll(remoteOwn);
        icons.addAll(enemies);
        remoteIcons=icons;
        if(filter!=0){
            remoteIcons.removeIf(d->!Presentation.show(filter,d.kind()));
            if(!Presentation.show(filter,-1)){contacts.clear();remoteOwn=List.of();}
            if(!Presentation.show(filter,1)){hostile.clear();enemies=List.of();}
        }
        tracks.values().removeIf(t->lastFrame-t.time>500_000_000L);
        first=Math.clamp(first,0,Math.max(0,count()-rows));
    }
    @Override public void removed(){
        preview.held=false;
        dragging=false;
        if(terrain!=null) {
            terrain.close();
            terrain=null;
            ru.player.cruisemissiles.client.gui.TabletTerrainMap.setMapOpen(false);
        }
        if(texture!=null)minecraft.getTextureManager().release(texture);
        texture=null;map=null;
        super.removed();
    }
    private void rebuild(){
        if(map==null || minecraft.level==null)return;
        var level=minecraft.level;
        originX=centerX;originZ=centerZ;extent=radius*1.35;
        var pixels=map.getPixels();
        int[] lastHeight=new int[GRID];
        var pos=new BlockPos.MutableBlockPos();
        for(int z=0;z<GRID;z++)for(int x=0;x<GRID;x++){
            int wx=(int)Math.floor(originX+((2*x+1.0)/GRID-1)*extent);
            int wz=(int)Math.floor(originZ+((2*z+1.0)/GRID-1)*extent);
            int color=0xff291b10;
            if(level.hasChunkAt(pos.set(wx,0,wz))){
                int y=level.getHeight(Heightmap.Types.WORLD_SURFACE,wx,wz)-1;
                pos.set(wx,y,wz);
                int rgb=level.getBlockState(pos).getMapColor(level,pos).col;
                double shade=.62+Math.clamp(z==0?0:y-lastHeight[x],-3,3)*.06;
                lastHeight[x]=y;
                if(rgb!=0){
                    int red=(int)((rgb>>16&255)*shade),green=(int)((rgb>>8&255)*shade),blue=(int)((rgb&255)*shade);
                    color=0xff000000|((blue+16)<<16)|((green+10)<<8)|red;
                }
            }
            else {
                int rgb=FlightTerrain.color(level,wx,wz);
                if(rgb!=0){
                    int red=(int)((rgb>>16&255)*.62),green=(int)((rgb>>8&255)*.62),blue=(int)((rgb&255)*.62);
                    color=0xff000000|((blue+16)<<16)|((green+10)<<8)|red;
                }
            }
            pixels.setPixelRGBA(x,z,color);
        }
        map.upload();
        map.setFilter(true,false);
    }
    private void surface(GuiGraphics g){
        g.fill(left,top,left+size,top+size,0xff101b29);
        if(terrain!=null && !flat) {
            terrain.draw(g,left,top,size,size,centerX,centerZ,2*radius/size);
            return;
        }
        if(texture==null)return;
        double scale=size/(2*radius);
        int x=left+(int)Math.round((originX-centerX-extent+radius)*scale);
        int z=top+(int)Math.round((originZ-centerZ-extent+radius)*scale);
        int side=(int)Math.round(2*extent*scale);
        g.enableScissor(left,top,left+size,top+size);
        g.blit(texture,x,z,side,side,0,0,GRID,GRID,GRID,GRID);
        g.disableScissor();
    }
    private int project(double offset){return size/2+(int)Math.clamp(Math.round(offset*size/(2*radius)),5-size/2,size/2-5);}
    private int mx(Entity e){return left+project(e.getPosition(partialFrame).x-centerX);}
    private int my(Entity e){return top+project(e.getPosition(partialFrame).z-centerZ);}
    private boolean inside(double x,double y){return x>=left && x<left+size && y>=top && y<top+size;}
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(button==0 && preview.held){preview.rotate(dx,dy);return true;}
        if(button!=0 || !dragging)return super.mouseDragged(x,y,button,dx,dy);
        if(!moved && Math.hypot(x-downX,y-downY)<3)return true;
        if (followingContact()) {
            followSelectedContact = false;
            dragX = panX;
            dragZ = panZ;
        }
        moved=true;
        dragX-=dx*2*radius/size;dragZ-=dy*2*radius/size;
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(button==0 && preview.held){preview.release();return true;}
        if(button==0 && dragging){
            dragging=false;
            if(!moved && inside(x,y) && Math.hypot(x-downX,y-downY)<3)mark(x,y);
            return true;
        }
        return super.mouseReleased(x,y,button);
    }
    private Entity nearest(double x,double y){
        Entity best=null;double dist=100;
        for(var p:contacts){
            double d=Math.pow(mx(p)-x,2)+Math.pow(my(p)-y,2);
            if(inside(mx(p),my(p)) && !p.isRemoved() && d<dist){best=p;dist=d;}
        }
        return best;
    }
    private boolean inPanel(double x,double y){
        return x>=panel && x<panel+panelWidth && y>=top && y<top+size;
    }
    private Entity rowAt(double x,double y){
        if(enemyTab || !inPanel(x,y))return null;
        int row=layout.row(y-top);
        if(row<0 || first+row>=contacts.size())return null;
        Entity p=contacts.get(first+row);
        return p.isRemoved()?null:p;
    }
    private static boolean storm(Entity e) {
        // The cursor may be over empty space or a contact may have just despawned.
        if(e==null || e.isRemoved())return false;
        return e instanceof StormEntity || StormEntity.marker(e)!=null || e instanceof AmwAnimation a && a.flightblocks$frame()>=0;
    }
    private static String contactType(Entity entity) {
        if (storm(entity)) return "storm_shadow";
        if(entity instanceof AmwInterceptor || entity instanceof StoreRelease)return FlightScale.label(FlightBlocks.kind(entity));
        if (entity instanceof ru.player.cruisemissiles.entity.MissileEntity) return "amw_missile";
        return null;
    }

    private static int contactColor(String type) {
        if ("storm_shadow".equals(type)) return 0xff64e5cd;
        if ("r27".equals(type)) return 0xffffc071;
        if ("r73".equals(type)) return 0xffc7a6ff;
        return 0xffafccda;
    }

    private void drawContact(GuiGraphics g, Entity contact, boolean selected) {
        Vec3 position = contact.getPosition(partialFrame);
        double dxWorld = position.x - centerX;
        double dzWorld = position.z - centerZ;
        double edge = MapPanel.edgeScale(dxWorld, dzWorld, radius);
        int x = Math.clamp(left + project(dxWorld * edge), left + 4, left + size - 5);
        int y = Math.clamp(top + project(dzWorld * edge), top + 4, top + size - 5);
        int color = selected ? 0xffffffff : contactColor(contactType(contact));
        if (hostile.contains(contact)) color = 0xffff5140;
        Vec3 heading = contact.getViewVector(partialFrame);
        double length = Math.hypot(heading.x,heading.z);
        double dx = length < .01 ? 0 : heading.x/length;
        double dy = length < .01 ? -1 : heading.z/length;
        g.fill(x-4,y-4,x+5,y+5,0xff101724);
        g.fill(x-2,y-2,x+3,y+3,color);
        for (int step=3;step<=8;step++) {
            int tipX = x+(int)Math.round(dx*step);
            int tipY = y+(int)Math.round(dy*step);
            g.fill(tipX,tipY,tipX+2,tipY+2,color);
        }
        drawLabel(g,x,y,contactType(contact),color);
        if (selected) g.renderOutline(x-5,y-5,11,11,color);
    }

    private Entity cardEntity;
    // Local preview only. Never pass this reference to the hostile selection channel.
    private Entity friendly;

    private static Component friendlyLabel(Entity e) {
        return Component.translatable("flightblocks.map.friendly",e.getId());
    }

    private void drawCard(GuiGraphics g,Entity hover) {
        if (layout.card()==0) return;
        String id=selectedType();
        if(friendly==null && contactType(hover)!=null)id=contactType(hover);
        cardEntity=null;
        if(!enemyTab){
            if(storm(friendly))cardEntity=friendly;
            else if(hover!=null && id.equals(contactType(hover)))cardEntity=hover;
            else for(Entity e:contacts)if(!e.isRemoved() && id.equals(contactType(e))){cardEntity=e;break;}
        }
        Entity shown=cardEntity;
        boolean storm = id.equals("storm_shadow");
        float pose=shown==null || !storm ? 70f : StormRenderer.presentation(shown,partialFrame);
        int cell=MapPanel.sprite(pose);
        int accent=contactColor(id);
        boolean rendered = preview.render(g,panel+4,top+14,panelWidth-8,layout.card()-16,pose,id);
        if(!rendered && storm) g.blit(SEQUENCE,panel+4,top+14,panelWidth-8,layout.card()-16,
            (cell%4)*384,(cell/4)*138,384,138,1536,552);
        g.fill(panel+4,top+4,panel+6,top+12,accent);
        String name=Component.translatable("entity.flightblocks."+id).getString();
        g.drawString(font,font.plainSubstrByWidth(name,panelWidth-34),panel+10,top+4,0xffedf5ff);
        g.drawString(font,"< >",panel+panelWidth-20,top+4,0xff85e4df);
        if(storm(shown)) {
            String label=font.plainSubstrByWidth(friendlyLabel(shown).getString(),panelWidth-18);
            int y=top+layout.card()-13;
            g.fill(panel+5,y-1,panel+10+font.width(label),y+9,0xdd112936);
            g.drawString(font,label,panel+8,y,0xff64e5cd);
        }
        g.fill(panel+4,top+layout.card()-2,panel+panelWidth-4,top+layout.card()-1,0xff345060);
    }
    private void drawList(GuiGraphics g,Entity hover){
        g.fillGradient(panel,top,panel+panelWidth,top+size,0xff142837,0xff0a1622);
        drawCard(g,hover);
        int start=top+layout.start();
        for(int i=0;i<2;i++){
            int x=panel+i*panelWidth/2;
            boolean foreign=i==1;
            int color=foreign?0xffff826e:0xff96ebf4;
            if(enemyTab==foreign)g.fill(x,tabTop(),x+panelWidth/2,start-2,foreign?0xff492630:0xff224456);
            var text=Component.translatable(foreign?"flightblocks.map.enemy":"flightblocks.map.own",foreign?enemies.size():ownCount());
            g.drawCenteredString(font,font.plainSubstrByWidth(text.getString(),panelWidth/2-3),x+panelWidth/4,start-14,color);
        }
        if(count()==0)g.drawString(font,Component.translatable("flightblocks.map.empty"),panel+6,start+5,0xffadc1ce);
        for(int i=0;i<rows && first+i<count();i++){
            if(enemyTab || first+i>=contacts.size()){
                var dot=enemyTab?enemies.get(first+i):remoteOwn.get(first+i-contacts.size());
                String label=FlightScale.label(dot.kind());
                int y=start+i*ROW;
                g.fill(panel+3,y,panel+panelWidth-5,y+ROW-2,enemyTab?0xff322333:0xff1a3040);
                g.fill(panel+3,y,panel+5,y+ROW-2,enemyTab?0xffff594b:contactColor(label));
                if (enemyTab && dot.id() == selectedContactId) {
                    g.renderOutline(panel+3,y,panelWidth-8,ROW-2,0xffffed8c);
                }
                g.drawString(font,Component.translatable("entity.flightblocks."+label),panel+8,y+3,enemyTab?0xffffb6ac:0xfff0f8ff);
                g.drawString(font,Component.translatable("flightblocks.map.distance",dot.id(),Math.round(distance(dot))),panel+8,y+14,0xffafccda);
                continue;
            }
            Entity p=contacts.get(first+i);
            if(p.isRemoved())continue;
            int y=start+i*ROW;
            boolean selected=hover==p || p==friendly;
            g.fill(panel+3,y,panel+panelWidth-5,y+ROW-2,selected?net.minecraft.util.FastColor.ARGB32.lerp((float)highlight,0xff1a3040,0xff305967):0xff1a3040);
            int accent=contactColor(contactType(p));
            g.fill(panel+3,y,panel+5,y+ROW-2,selected?0xffffffff:accent);
            if (storm(p)) {
                int right=panel+panelWidth-10;
                g.fill(right-7,y+6,right-2,y+11,accent);
                g.fill(right-2,y+7,right,y+10,accent);
            }
            String type=contactType(p);
            String display=type==null?p.getName().getString():Component.translatable("entity.flightblocks."+type).getString();
            String name=font.plainSubstrByWidth(display,panelWidth-(storm(p)?28:16));
            g.drawString(font,name,panel+8,y+3,0xfff0f8ff);
            g.drawString(font,Component.translatable("flightblocks.map.distance",p.getId(),Math.round(p.distanceTo(plane))),panel+8,y+14,0xffafccda);
        }
        if(count()>rows){
            int span=rows*ROW,thumb=Math.max(6,span*rows/count());
            int y=start+(span-thumb)*first/(count()-rows);
            g.fill(panel+panelWidth-3,y,panel+panelWidth-1,y+thumb,0xff83dbdf);
        }
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(cardAt(x,y)){preview.zoom(dy);return true;}
        if(inPanel(x,y)){
            first=Math.clamp(first-(int)Math.signum(dy),0,Math.max(0,count()-rows));
            return true;
        }
        if(!inside(x,y))return false;
        double next=Math.clamp(goal*Math.pow(.8,Math.clamp(dy,-6.,6.)),32,FlightScale.STORES);
        if (!followingContact()) {
            dragX+=(x-left-size*.5)*2*(goal-next)/size;
            dragZ+=(y-top-size*.5)*2*(goal-next)/size;
        }
        goal=next;return true;
    }
    private boolean launchHeld;
    private boolean readyToFire() {
        var player = minecraft.player;
        if (player == null || player.getVehicle() != plane || plane.isRemoved()
                || plane.getFirstPassenger() != player) return false;
        if (plane.stormSelected(player))
            return !navPin && plane.getUUID().equals(markedPlane) && pin != null && pin.y() != null;
        return AirTargets.restricted(player) && selectedPlane == plane && selectedContactId >= 0;
    }

    private void fireSelected() {
        syncSelection(plane, minecraft);
        if (!readyToFire()) return;
        // Remote contacts may only exist on the server. Keep the map selection in sync.
        org.joml.Vector3f point = null;
        if (plane.stormSelected(minecraft.player)) {
            point = new org.joml.Vector3f(pin.x(), pin.y(), pin.z());
        } else {
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FlightLink.Contact(selectedContactId));
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
            new com.atsuishio.superbwarfare.network.message.send.VehicleFireMessage(null, point, null, null));
    }

    private boolean overLaunch(double x, double y) {
        return x >= width-102 && x < width-4 && y >= height-17 && y < height-2;
    }

    @Override public boolean keyReleased(int key,int scan,int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) launchHeld = false;
        return super.keyReleased(key,scan,mods);
    }

    @Override public boolean keyPressed(int key,int scan,int mods){
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (!launchHeld) fireSelected();
            launchHeld = true;
            return true;
        }
        if(key==GLFW.GLFW_KEY_F){cycleFilter();return true;}
        if(key==GLFW.GLFW_KEY_C){
            minecraft.setScreen(new MapCoordinates(this,pin==null?"":pin.coordinates()));
            return true;
        }
        if(key==GLFW.GLFW_KEY_M){minecraft.setScreen(new TabletView(this,plane));return true;}
        if(key==GLFW.GLFW_KEY_B){toggleSurface();return true;}
        if(key==GLFW.GLFW_KEY_DELETE){
            if(plane.navigator(minecraft.player))
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FlightLink.Nav(plane.getId(),0,0,0,true));
            friendly=null;unselect();forget();return true;
        }
        if(key==GLFW.GLFW_KEY_R){followSelectedContact=false;dragX=dragZ=0;goal=128;return true;}
        if(KEY.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    private void toggleSurface(){
        flat=!flat;
        if(flat){ru.player.cruisemissiles.client.gui.TabletTerrainMap.setMapOpen(false);rebuild();}
        else updateTerrain();
    }
    private void cycleFilter(){
        filter=(filter+1)%4;
        first=0;enemyTab=filter==3;friendly=cardEntity=null;previewType=null;
        sample();
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if (button == 0 && overLaunch(x,y) && readyToFire()) {
            fireSelected();
            return true;
        }
        if(button==0 && y>=4 && y<20 && x>=left && x<left+size){cycleFilter();return true;}
        if(button==0 && inPanel(x,y) && y>=tabTop() && y<top+layout.start()){
            enemyTab=x>=panel+panelWidth/2;
            if(!Presentation.show(filter,enemyTab?1:-1)){filter=0;sample();}
            first=0;previewType=null;cardEntity=null;friendly=null;
            if(enemyTab){goal=FlightScale.STORES;dragX=dragZ=0;}
            return true;
        }
        int row=layout.row(y-top);
        if(inPanel(x,y) && row>=0 && (enemyTab || first+row>=contacts.size())){
            if(first+row<count()){
                var dot=enemyTab?enemies.get(first+row):remoteOwn.get(first+row-contacts.size());
                if(!enemyTab && dot.kind()<0 && (button==0 || button==1)){
                    subscribe(minecraft,plane,dot.id(),minecraft.level.getEntity(dot.id()),false);
                    onClose();
                    return true;
                }
                friendly=null;
                String type = FlightScale.label(dot.kind());
                previewType = "amw_missile".equals(type) ? null : type;
                if (enemyTab && button == 0 && plane.getFirstPassenger() == minecraft.player) {
                    toggleContact(dot.id());
                } else {
                    followSelectedContact = false;
                }
                dragX=dot.x()-plane.getX();dragZ=dot.z()-plane.getZ();goal=512;
            }
            return true;
        }
        if (cardAt(x,y)) {
            if(button==0 && y<top+14){
                var types=plane.stores();
                previewType=types.get((types.indexOf(selectedType())+1)%types.size());
                friendly=null;
                preview.reset();
                return true;
            }
            if (button == 0) preview.press();
            if (button == 1) {
                if (storm(cardEntity) && contacts.contains(cardEntity) && !hasShiftDown()) {
                    openCamera(cardEntity);
                } else preview.reset();
            }
            return true;
        }
        if(button==0 && y>=4 && y<20 && x>=panel && x<panel+panelWidth){
            if(x<panel+panelWidth/2)minecraft.setScreen(new TabletView(this,plane));
            else toggleSurface();
            return true;
        }
        if(inside(x,y) && (button==0 || button==1)) {
            Entity own=nearest(x,y);
            if((storm(own) && (button==1 || !enemyTab)) || (own instanceof AmwInterceptor && button==1)) {
                if(button==1)openCamera(own);
                else {
                    friendly=friendly==own?null:own;
                    previewType=null;
                    cardEntity=friendly;
                    preview.reset();
                }
                return true;
            }
        }
        if((button==0 || button==1) && inside(x,y) && plane.getFirstPassenger()==minecraft.player){
            int aircraft=-1;
            double best=81;
            for(var dot:remoteIcons){
                if(dot.kind()!=0 || !dot.selectable())continue;
                var track=sampleTrack(dot);
                double dx=track.x-centerX,dz=track.z-centerZ;
                double scale=MapPanel.edgeScale(dx,dz,radius);
                int px=Math.clamp(left+project(dx*scale),left+4,left+size-5);
                int py=Math.clamp(top+project(dz*scale),top+4,top+size-5);
                double dist=(x-px)*(x-px)+(y-py)*(y-py);
                if(dist<best){best=dist;aircraft=dot.id();}
            }
            if(aircraft>=0){
                toggleContact(aircraft);
                return true;
            }
            Entity hit=iconAt(x,y);
            if(hit!=null){
                toggleContact(hit.getId());
                return true;
            }
        }
        if(button==0 && inside(x,y)){dragging=true;moved=false;downX=x;downY=y;return true;}
        if(button!=1 && !(button==0 && inPanel(x,y)))return super.mouseClicked(x,y,button);
        Entity p=inPanel(x,y)?rowAt(x,y):nearest(x,y);
        if (p != null) openCamera(p);
        return true;
    }

    private void openCamera(Entity entity) {
        if (entity.isRemoved() || entity.level() != plane.level()) return;
        if(storm(entity) && minecraft.player!=null)
            minecraft.player.displayClientMessage(friendlyLabel(entity),true);
        begin(minecraft,plane,entity,false);
        onClose();
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        g.fillGradient(0,0,width,height,0xe0081725,0xf0050d16);
        g.fill(left-4,top-4,panel+panelWidth+4,top+size+4,0xaa030a10);
        g.fill(left,4,left+size,20,0xff193745);
        String filterText=Component.translatable("flightblocks.filter."+filter).getString();
        g.drawCenteredString(font,font.plainSubstrByWidth("F · "+filterText,size-4),left+size/2,8,0xffffffff);
        int mid=panel+panelWidth/2;
        g.fill(panel,4,mid-1,20,0xff185565);
        g.fill(mid+1,4,panel+panelWidth,20,0xff203d50);
        g.drawCenteredString(font,"M · AMW",(panel+mid)/2,8,0xffc7fff6);
        g.drawCenteredString(font,flat?"B · AMW":"B · J",(mid+panel+panelWidth)/2,8,0xffc7dae8);
        g.fill(left-1,top-1,left+size+1,top+size+1,0xff477782);
        long now=System.nanoTime();
        double ease=lastFrame==0?1:1-Math.exp(-14*Math.clamp((now-lastFrame)*1e-9,0,.2));
        lastFrame=now;partialFrame=partial;
        radius+=(goal-radius)*ease;
        Vec3 center=plane.getPosition(partial);
        updateFollow(center, partial);
        panX+=(dragX-panX)*ease;panZ+=(dragZ-panZ)*ease;
        centerX=center.x+panX;centerZ=center.z+panZ;
        surface(g);
        double step=Math.pow(2,Math.floor(Math.log(radius/3)/Math.log(2)));
        for(double wx=Math.ceil((centerX-radius)/step)*step;wx<centerX+radius;wx+=step){
            int k=left+(int)((wx-centerX+radius)*size/(2*radius));
            g.fill(k,top,k+1,top+size,0x3371b8c5);
        }
        for(double wz=Math.ceil((centerZ-radius)/step)*step;wz<centerZ+radius;wz+=step){
            int k=top+(int)((wz-centerZ+radius)*size/(2*radius));
            g.fill(left,k,left+size,k+1,0x3371b8c5);
        }
        int cx=mx(plane),cy=my(plane);
        g.fill(left+size/2-7,top,left+size/2+7,top+13,0xc00b1926);
        g.drawString(font,Component.translatable("flightblocks.map.north"),left+size/2-3,top+3,0xffffffff);
        g.fill(left+3,top+size-22,left+12+Math.max(32,(int)(step*size/(2*radius))),top+size-3,0xbb091723);
        g.fill(left+7,top+size-8,left+7+(int)(step*size/(2*radius)),top+size-7,0xffd0e9fa);
        g.drawString(font,Component.translatable("flightblocks.map.scale",(int)step),left+7,top+size-19,0xffd0e9fa);
        g.fill(cx-6,cy-1,cx+7,cy+2,0xff78f8ff);
        g.fill(cx-1,cy-6,cx+2,cy+7,0xff78f8ff);
        BlockPos wp=plane.waypoint();
        if(wp!=null){
            int wx=left+project(wp.getX()+.5-centerX), wz=top+project(wp.getZ()+.5-centerZ);
            if(wx>=left+7 && wx<left+size-7 && wz>=top+7 && wz<top+size-7){
                g.renderOutline(wx-6,wz-6,13,13,0xff6affcb);
                g.drawCenteredString(font,"NAV",wx,wz-16,0xff6affcb);
            }
        }
        if (pin != null) {
            int px=left+project(pin.x()+.5-centerX), py=top+project(pin.z()+.5-centerZ);
            g.renderOutline(px-5,py-5,11,11,0xffffd063);
            g.fill(px-1,py-1,px+2,py+2,0xffffd063);
        }
        var hover=inPanel(x,y)?rowAt(x,y):nearest(x,y);
        int id=hover==null?-1:hover.getId();
        if(id!=hovered){highlight=0;hovered=id;}
        highlight+=(1-highlight)*ease;
        drawList(g,hover);
        g.enableScissor(left,top,left+size,top+size);
        try {
            used=0;
            drawRemote(g);
            for (var contact : contacts) {
                if (!contact.isRemoved()) drawContact(g,contact,contact==hover || contact==friendly);
                if(contact==friendly && !contact.isRemoved())
                    g.renderOutline(mx(contact)-7,my(contact)-7,15,15,0xff64e5cd);
            }
            for(var entity:hostile){
                if(entity.isRemoved() || !entity.isAlive())continue;
                if (!MapContact.enemy(plane, entity)) continue;
                int u=mx(entity),v=my(entity);
                if (!inside(u, v)) {
                    drawContact(g, entity, false);
                    continue;
                }
                for(int j=-5;j<=5;j++){
                    int w=5-Math.abs(j);
                    g.fill(u-w,v+j,u+w+1,v+j+1,0xffff5140);
                }
                g.fill(u-1,v-2,u+2,v+3,0xff391524);
                drawLabel(g,u,v,contactType(entity),0xffffaaa0);
                if(entity==selectedContact)g.renderOutline(u-7,v-7,15,15,0xffffed8c);
            }
            flushLabels(g);
        } finally {
            g.disableScissor();
        }
        var status=hover==null?Component.translatable("flightblocks.map.count",ownCount(),Math.round(radius)):hover.getName();

        if(pin!=null && hover==null)status=Component.translatable(pin.y()==null ? (heightFailed?"flightblocks.map.pin_xz":"flightblocks.map.wait_height") : "flightblocks.map.pin_coordinates",pin.coordinates());
        Entity under=inside(x,y)?iconAt(x,y):null;
        if(under!=null)status=Component.translatable(under==selectedContact?"flightblocks.map.clear_contact":"flightblocks.map.select_contact",under.getName());
        Entity info=storm(hover) && !enemyTab ? hover : (hover==null && under==null ? friendly : null);
        if(storm(info))status=info.getName().copy().append(" · ").append(friendlyLabel(info));
        if (cardAt(x,y)) {
            String hint = storm(cardEntity) ? "flightblocks.preview.follow" : "flightblocks.preview.controls";
            status = Component.translatable(hint);
        }
        if(y>=4 && y<20 && x>=panel && x<panel+panelWidth)
            status=Component.translatable(x<panel+panelWidth/2?"flightblocks.map.tablet":"flightblocks.map.layer");
        g.drawCenteredString(font,font.plainSubstrByWidth(status.getString(),width-8),width/2,height-26,storm(hover)?0xff64e5cd:0xffffda8b);
        Component footer = Component.translatable("flightblocks.map.hint");
        if (inside(x, y)) {
            MapPin point = mapPin(x, y);
            BlockPos surface = surfacePoint(minecraft.level, point);
            String elevation = surface == null ? "—" : Integer.toString(surface.getY());
            if(surface==null){
                int cached=ru.player.cruisemissiles.client.gui.TabletTerrainMap.querySurfaceY(minecraft.level,point.x(),point.z());
                if(cached<=0)cached=ru.player.cruisemissiles.client.gui.TabletTerrainMap.queryCartographicY(minecraft.level,point.x(),point.z());
                if(cached!=Integer.MIN_VALUE && !minecraft.level.isOutsideBuildHeight(cached-1))
                    elevation="~"+(cached-1);
                if(pin!=null && pin.y()!=null && point.x()==pin.x() && point.z()==pin.z())elevation=pin.y().toString();
            }
            footer = Component.translatable("flightblocks.map.cursor_coordinates",
                point.x(), elevation, point.z());
        }
        int footerWidth = width;
        if (readyToFire()) {
            footerWidth -= 106;
            g.fill(width-102,height-17,width-4,height-2,overLaunch(x,y)?0xff256875:0xff163947);
            g.renderOutline(width-102,height-17,98,15,0xff64e5cd);
            g.drawCenteredString(font,Component.translatable("flightblocks.map.launch"),width-53,height-13,0xffffffff);
        }
        g.drawCenteredString(font, font.plainSubstrByWidth(footer.getString(), footerWidth-8),
            footerWidth/2, height-13, 0xffffffff);
    }
}
