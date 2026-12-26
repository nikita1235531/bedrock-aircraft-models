package flightblocks;

import static flightblocks.Deck.*;
import static flightblocks.TabletLayout.Rect;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

final class FlightMap extends Screen {
    private final List<Entity> hostile=new ArrayList<>();
    private int selectedContactId=-1;
    private Entity selectedContact;
    private record Dot(int id,int kind,double x,double z,boolean selectable,int variant) {
        String label(){return kind==0?FlightBlocks.IDS[variant]:FlightScale.label(kind);}
    }
    private void toggleContact(int id){
        Tactical.send(Avionics.LOCK,id,0,0);
        followSelectedContact=true;
    }
    private Entity iconAt(double x,double y){
        Entity pick=null;
        double best=81;
        for(var e:hostile){
            double d=Math.pow(mx(e)-x,2)+Math.pow(my(e)-y,2);
            if(d<best && inside(mx(e),my(e)) && !e.isRemoved()){pick=e;best=d;}
        }
        return pick;
    }
    private final Jet plane;
    private final List<Entity> contacts = new ArrayList<>();
    private int size, left, top, refresh;
    private double centerX,centerZ;
    private static final int ROW=MapPanel.ROW;
    private static final net.minecraft.resources.ResourceLocation SEQUENCE =
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("flightblocks","textures/gui/storm_sequence.png");
    private final ModelCard preview=new ModelCard();
    private boolean flat;
    private boolean enemyTab;
    private String previewType;
    private List<Dot> enemies=List.of(), remoteOwn=List.of(), remoteIcons=List.of();
    private int ownCount(){return contacts.size()+remoteOwn.size();}
    private double distance(Dot dot){
        return Math.hypot(dot.x()-plane.getX(),dot.z()-plane.getZ());
    }
    private int count(){return enemyTab?enemies.size():ownCount();}
    private int tabTop(){return top+layout.start()-17;}
    private String selectedType(){
        if(friendly!=null)return Missile.store(friendly).id;
        if(previewType!=null)return previewType;
        return plane.systems.weapon().id;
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
            g.fill(x,top+y,x+w,top+y+12,GLASS);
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
                int tint=dot.selectable()?RED:CYAN;
                g.fill(x-4,y-4,x+5,y+5,GLASS);
                g.fill(x-1,y-4,x+2,y+5,tint);
                g.fill(x-4,y-1,x+5,y+1,tint);
                g.fill(x-2,y+3,x+3,y+4,tint);
            } else if(dot.kind()<0){
                g.fill(x-4,y-4,x+5,y+5,FIELD);
                g.renderOutline(x-4,y-4,9,9,CYAN);
            }
            else for(int j=-4;j<=4;j++){
                int w=4-Math.abs(j);
                g.fill(x-w,y+j,x+w+1,y+j+1,RED);
            }
            if (dot.id() == selectedContactId) g.renderOutline(x-7,y-7,15,15,GOLD);
            if(dot.kind()!=0){
                String label=FlightScale.label(dot.kind());
                drawLabel(g,x,y,label,dot.kind()<0?CYAN:RED);
            }
        }
    }

    private boolean cardAt(double x,double y){
        return layout.card()>0 && inPanel(x,y) && y<top+layout.card();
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

    private static java.util.UUID markedPlane;
    private double downX,downY;
    private static MapPin pin;
    private static int pinSerial;
    private static boolean heightFailed,navPin;
    private MapPin mapPin(double x,double y){
        return new MapPin(MapPixels.world(x-left,size,centerX,radius),
                          MapPixels.world(y-top,size,centerZ,radius));
    }
    static void forget(){
        markedPlane=null;pin=null;pinSerial++;heightFailed=false;navPin=false;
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
        followSelectedContact=false;
        savePin(plane,clicked, surfacePoint(minecraft.level,clicked));
    }


    private static boolean operator(Jet plane,net.minecraft.world.entity.player.Player player){
        return player!=null&&player.getVehicle()==plane&&(plane.variant==6||plane.getFirstPassenger()==player);
    }
    private static void savePin(Jet plane,MapPin location,BlockPos block){
        forget();
        var crew=Minecraft.getInstance().player;
        if(crew==null||crew.getVehicle()!=plane)return;
        navPin=!operator(plane,crew);
        markedPlane=plane.getUUID();
        if(block==null){
            // Do not keep the previous mark armed while the new Y is pending.
            if(!navPin)Tactical.order(Avionics.CLEAR_MARK);
            pin=location;
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new Avionics.Surface(plane.getId(),pinSerial,pin.x(),pin.z()));
        }else{
            pin=new MapPin(block.getX(),block.getY(),block.getZ());
            Tactical.send(navPin?Avionics.WAYPOINT:Avionics.MARK,block.getX(),block.getY(),block.getZ());
        }
    }
    static void height(Avionics.Height response){
        var player=Minecraft.getInstance().player;
        if(player==null || !(player.getVehicle() instanceof Jet plane) || plane.getId()!=response.plane()
                || !plane.getUUID().equals(markedPlane) || pin==null || navPin!=(!operator(plane,player))
                || !pin.matches(pinSerial,response.serial(),response.x(),response.z()))return;
        if(plane.level().isOutsideBuildHeight(response.y()) || !FlightScale.pin(plane.variant,pin.x()-plane.getX(),pin.z()-plane.getZ())){
            heightFailed=true;
            player.displayClientMessage(Component.translatable("flightblocks.map.no_height"),true);
            return;
        }
        var block=new BlockPos(pin.x(),response.y(),pin.z());
        savePin(plane,pin,block);
        player.displayClientMessage(Component.translatable("flightblocks.map.pin_coordinates",block.toShortString()),true);
    }

    boolean isOpenFor(Entity vehicle) {
        return vehicle == plane && !plane.isRemoved();
    }

    private boolean validPin(MapPin point) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.getWorldBorder().isWithinBounds(new BlockPos(point.x(),0,point.z()))) return false;
        if(!FlightScale.pin(plane.variant,point.x()-plane.getX(),point.z()-plane.getZ()))return false;
        return point.y() == null || (point.y() >= level.getMinBuildHeight() && point.y() < level.getMaxBuildHeight());
    }

    boolean setCoordinatePin(MapPin point) {
        var minecraft=Minecraft.getInstance(); // P can open the editor before the map has been initialised.
        if (minecraft.player == null || !isOpenFor(minecraft.player.getVehicle()) || !validPin(point)) return false;
        BlockPos block = point.y() == null ? surfacePoint(minecraft.level,point) : new BlockPos(point.x(),point.y(),point.z());
        savePin(plane,point,block);
        fitRoute(point);
        return true;
    }
    private void fitRoute(MapPin point){
        followSelectedContact=false;
        double dx=point.x()+.5-plane.getX(),dz=point.z()+.5-plane.getZ();
        dragX=panX=dx*.5;
        dragZ=panZ=dz*.5;
        radius=goal=FlightScale.routeRadius(dx,dz);
    }
    private double dragX,dragZ;
    private boolean followSelectedContact = true;

    private Presentation.Track sampleTrack(Dot dot) {
        var track = tracks.computeIfAbsent(dot.id(), key -> new Presentation.Track());
        if (track.time != lastFrame) track.sample(dot.x(), dot.z(), lastFrame);
        return track;
    }

    private boolean followingContact() {
        if(!followSelectedContact || selectedContactId<0)return false;
        for(var dot:remoteIcons)if(dot.id()==selectedContactId)return dot.selectable();
        return selectedContact!=null && Presentation.show(filter,
                selectedContact instanceof Jet ? 0 : 1);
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
        for (Dot dot : remoteIcons) {
            if (dot.id() == selectedContactId && dot.selectable()) {
                var track = sampleTrack(dot);
                dragX = track.x - planePosition.x;
                dragZ = track.z - planePosition.z;
                return;
            }
        }
    }
    private TabletLayout ui;

    FlightMap(Jet plane) {
        super(Component.translatable("flightblocks.map.title"));
        this.plane=plane;
        if(!plane.getUUID().equals(markedPlane)||navPin!=(!operator(plane,Minecraft.getInstance().player)))forget();
        if(pin==null && plane.systems.target!=null && operator(plane,Minecraft.getInstance().player)){
            BlockPos t=plane.systems.target;
            markedPlane=plane.getUUID();
            pin=new MapPin(t.getX(),t.getY(),t.getZ());
        }
        if(pin!=null)fitRoute(pin);
        else radius=goal=defaultRadius();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        ui=TabletLayout.of(width,height);
        panelWidth=ui.list();size=ui.size();
        left=ui.mapX();top=ui.top();panel=ui.listX();
        layout=MapPanel.layout(size,panelWidth,true);
        rows=layout.rows();
        centerX=plane.getX()+panX;centerZ=plane.getZ()+panZ;
        if(map==null){
            map=new net.minecraft.client.renderer.texture.DynamicTexture(GRID,GRID,false);
            texture=minecraft.getTextureManager().register("flightblocks_map",map);
        }
        sample();
        rebuild();
    }
    @Override public void tick(){
        if(minecraft.player==null||!isOpenFor(minecraft.player.getVehicle())){onClose();return;}
        if(++refresh%2==0)sample();
        if(refresh%15==0 || Math.abs(centerX-originX)+radius>extent || Math.abs(centerZ-originZ)+radius>extent || radius<extent*.42)rebuild();
    }
    private void sample(){
        var state=plane.systems;
        selectedContactId=state.locked>=0?state.locked:state.seeker.candidate;
        selectedContact=plane.level().getEntity(selectedContactId);
        contacts.clear();
        hostile.clear();
        List<Dot> icons=new ArrayList<>();
        for(var e:state.contacts){
            int kind=e.mapKind();
            if(!Presentation.show(filter,kind))continue;
            var local=plane.level().getEntity(e.id());
            if(kind<0 && Missile.tracked(local))contacts.add(local);
            if(kind>0 && e.selectable() && local!=null)hostile.add(local);
            icons.add(new Dot(e.id(),kind,e.x(),e.z(),e.selectable(),e.kind()));
        }
        remoteIcons=List.copyOf(icons);
        contacts.sort(Comparator.comparingDouble(plane::distanceToSqr));
        if(!contacts.contains(friendly))friendly=null;
        var ids=new java.util.HashSet<Integer>();
        for(var e:contacts)ids.add(e.getId());
        var merged=MapRows.merge(icons,ids,List.of(),Dot::id,Dot::kind,Comparator.comparingDouble(this::distance));
        var rowsWithPlanes=new ArrayList<>(merged.foreign());
        for(var dot:icons)if(dot.kind()==0&&dot.selectable())rowsWithPlanes.add(dot);
        rowsWithPlanes.sort(Comparator.comparingDouble(this::distance));
        enemies=List.copyOf(rowsWithPlanes);
        remoteOwn=merged.remoteOwn();
        tracks.values().removeIf(t->lastFrame-t.time>500_000_000L);
        first=Math.clamp(first,0,Math.max(0,count()-rows));
    }
    @Override public void removed(){
        preview.held=false;
        dragging=false;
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
        java.util.Arrays.fill(lastHeight,Integer.MIN_VALUE);
        var pos=new BlockPos.MutableBlockPos();
        for(int z=0;z<GRID;z++)for(int x=0;x<GRID;x++){
            int wx=(int)Math.floor(originX+((2*x+1.0)/GRID-1)*extent);
            int wz=(int)Math.floor(originZ+((2*z+1.0)/GRID-1)*extent);
            int color=0xff291b10;
            if(level.hasChunkAt(pos.set(wx,0,wz))){
                int y=level.getHeight(Heightmap.Types.WORLD_SURFACE,wx,wz)-1;
                pos.set(wx,y,wz);
                int rgb=level.getBlockState(pos).getMapColor(level,pos).col;
                double shade=MapPixels.shade(flat,y,lastHeight[x]);
                lastHeight[x]=y;
                if(rgb!=0){
                    int red=(int)((rgb>>16&255)*shade),green=(int)((rgb>>8&255)*shade),blue=(int)((rgb&255)*shade);
                    color=0xff000000|((blue+16)<<16)|((green+10)<<8)|red;
                }
            }
            else {
                lastHeight[x]=Integer.MIN_VALUE;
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
        g.fill(left,top,left+size,top+size,FIELD);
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

    private static boolean cruise(Entity e){return Missile.storm(e)||Missile.kh59(e);}
    private static String contactType(Entity e){
        if(Missile.tracked(e))return Missile.store(e).id;
        return e instanceof ru.player.cruisemissiles.entity.MissileEntity?"amw_missile":null;
    }
    private void drawContact(GuiGraphics g, Entity contact, boolean selected) {
        Vec3 position = contact.getPosition(partialFrame);
        double dxWorld = position.x - centerX;
        double dzWorld = position.z - centerZ;
        double edge = MapPanel.edgeScale(dxWorld, dzWorld, radius);
        int x = Math.clamp(left + project(dxWorld * edge), left + 4, left + size - 5);
        int y = Math.clamp(top + project(dzWorld * edge), top + 4, top + size - 5);
        int color = selected ? 0xffffffff : CYAN;
        if (hostile.contains(contact)) color = RED;
        Vec3 heading = contact.getViewVector(partialFrame);
        double length = Math.hypot(heading.x,heading.z);
        double dx = length < .01 ? 0 : heading.x/length;
        double dy = length < .01 ? -1 : heading.z/length;
        g.fill(x-4,y-4,x+5,y+5,FIELD);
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
            if(Missile.tracked(friendly))cardEntity=friendly;
            else if(hover!=null && id.equals(contactType(hover)))cardEntity=hover;
            else for(Entity e:contacts)if(!e.isRemoved() && id.equals(contactType(e))){cardEntity=e;break;}
        }
        Entity shown=cardEntity;
        boolean storm = id.equals("storm_shadow");
        float pose=shown==null || !(storm||id.equals("scalp_eg")) ? 70f : StoreRenderer.age(shown,partialFrame);
        int cell=MapPanel.sprite(pose);
        int accent=enemyTab?RED:CYAN;
        boolean rendered = preview.render(g,panel+4,top+14,panelWidth-8,layout.card()-16,pose,id);
        if(!rendered && storm) g.blit(SEQUENCE,panel+4,top+14,panelWidth-8,layout.card()-16,
            (cell%4)*384,(cell/4)*138,384,138,1536,552);
        g.fill(panel+4,top+4,panel+6,top+12,accent);
        String name=Component.translatable("entity.flightblocks."+id).getString();
        g.drawString(font,font.plainSubstrByWidth(name,panelWidth-34),panel+10,top+4,WHITE);
        text(g,"<",panel+panelWidth-24,top+4,CYAN);
        text(g,">",panel+panelWidth-11,top+4,CYAN);
        if(Missile.tracked(shown)) {
            String label=font.plainSubstrByWidth(friendlyLabel(shown).getString(),panelWidth-18);
            int y=top+layout.card()-13;
            g.fill(panel+5,y-1,panel+10+font.width(label),y+9,GLASS);
            g.drawString(font,label,panel+8,y,ACCENT);
        }
        g.fill(panel+4,top+layout.card()-2,panel+panelWidth-4,top+layout.card()-1,LINE);
    }
    private void drawList(GuiGraphics g,Entity hover,int mx,int my){
        box(g,panel,top,panelWidth,size,PANEL,LINE);
        drawCard(g,hover);
        int start=top+layout.start();
        for(int i=0;i<2;i++){
            int x=panel+i*panelWidth/2;
            boolean foreign=i==1;
            var title=Component.translatable(foreign?"flightblocks.map.enemy":"flightblocks.map.own",foreign?enemies.size():ownCount());
            boolean hot=mx>=x&&mx<x+panelWidth/2&&my>=tabTop()&&my<start;
            control(g,x+1,tabTop(),panelWidth/2-2,16,title.getString(),enemyTab==foreign,hot,true);
        }
        if(count()==0)center(g,Component.translatable("flightblocks.map.empty").getString(),panel,start+8,panelWidth,GREY);
        for(int i=0;i<rows && first+i<count();i++){
            int index=first+i,y=start+i*ROW;
            String id;
            int number;
            long metres;
            boolean selected;
            if(enemyTab||index>=contacts.size()){
                var dot=enemyTab?enemies.get(index):remoteOwn.get(index-contacts.size());
                id=dot.label();
                number=dot.id();
                metres=Math.round(distance(dot));
                selected=number==selectedContactId;
            }else{
                Entity contact=contacts.get(index);
                if(contact.isRemoved())continue;
                id=contactType(contact);
                number=contact.getId();
                metres=Math.round(contact.distanceTo(plane));
                selected=contact==hover||contact==friendly;
            }
            boolean hot=inPanel(mx,my)&&layout.row(my-top)==i;
            int accent=enemyTab?RED:CYAN;
            g.fill(panel+3,y,panel+panelWidth-5,y+ROW-2,hot?HOVER:selected?ACTIVE:FIELD);
            g.fill(panel+3,y,panel+5,y+ROW-2,accent);
            if(selected)g.renderOutline(panel+3,y,panelWidth-8,ROW-2,GOLD);
            int tx=panel+9;
            if(!"amw_missile".equals(id)&&!id.startsWith("su_")&&!id.startsWith("mig_")){
                icon(g,id,tx,y+4,27,7);
                tx+=30;
            }
            text(g,fit(Component.translatable("entity.flightblocks."+id).getString(),panel+panelWidth-tx-8),tx,y+3,accent);
            text(g,fit(Component.translatable("flightblocks.map.distance",number,metres).getString(),panelWidth-18),panel+9,y+14,GREY);
        }
        if(count()>rows){
            int span=rows*ROW,thumb=Math.max(6,span*rows/count());
            int y=start+(span-thumb)*first/(count()-rows);
            g.fill(panel+panelWidth-3,y,panel+panelWidth-1,y+thumb,ACCENT);
        }
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(cardAt(x,y)){preview.zoom(dy);return true;}
        if(inPanel(x,y)){
            first=Math.clamp(first-(int)Math.signum(dy),0,Math.max(0,count()-rows));
            return true;
        }
        if(!inside(x,y))return false;
        double next=Math.clamp(goal*Math.pow(.8,Math.clamp(dy,-6.,6.)),32,FlightScale.pinRange(plane.variant));
        if (!followingContact()) {
            dragX+=(x-left-size*.5)*2*(goal-next)/size;
            dragZ+=(y-top-size*.5)*2*(goal-next)/size;
        }
        goal=next;return true;
    }
    private boolean launchHeld;

    private String blocked(){
        var s=plane.systems;
        if(minecraft.player==null||!operator(plane,minecraft.player))return "crew";
        if(!plane.isAlive()||s.cooldown>0||s.blackout())return "wait";
        if(s.fold>.01f)return "fold";
        if(s.gunMode)return s.rounds>0?null:"noAmmo";
        if(s.ammo[s.selected]<=0)return "noAmmo";
        if(!s.weapon().ground())return s.locked>=0?null:s.seeker.candidate>=0?"acquiring":s.seeker.lost>0?"lost":"noLock";
        if(pin!=null&&pin.y()==null&&!heightFailed)return "checkY";
        if(navPin||pin==null||!FlightScale.pin(plane.variant,pin.x()-plane.getX(),pin.z()-plane.getZ())||pin.y()==null||s.target==null||
                !s.target.equals(new BlockPos(pin.x(),pin.y(),pin.z())))return "noMark";
        if(!LaunchCourse.allows(s.weapon(),plane,s.target))return "alignCourse";
        if(s.weapon()==Weapon.KAB500)
            return plane.onGround()||!Kab500.reachable(plane.position(),s.target)?"bombRange":null;
        var level=plane.level();
        if(level.hasChunkAt(plane.blockPosition())&&
            plane.getY()-level.getHeight(Heightmap.Types.WORLD_SURFACE,plane.getBlockX(),plane.getBlockZ())<80)return "low";
        return null;
    }
    private void fireSelected(){if(blocked()==null)Tactical.order(Avionics.FIRE);}
    private int defaultRadius(){
        return FlightScale.mapRadius(plane.systems.weapon());
    }
    private void recenter(){
        followSelectedContact=false;
        if(pin!=null){fitRoute(pin);return;}
        dragX=dragZ=0;
        goal=defaultRadius();
    }
    private void clearSelection(){
        Tactical.order(Avionics.CLEAR);
        friendly=null;previewType=null;forget();
    }
    private void editPin(){minecraft.setScreen(new MapCoordinates(this,pin==null?"":pin.coordinates()));}
    private void cycleStore(boolean gun){
        if(!operator(plane,minecraft.player))return;
        Tactical.send(Avionics.CYCLE,gun?-1:0,0,0);
        previewType=null;friendly=null;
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
        if(Tactical.matches(89,key,scan)){cycleStore(false);return true;}
        if(Tactical.matches(72,key,scan)){cycleStore(true);return true;}
        if(key==GLFW.GLFW_KEY_F){cycleFilter();return true;}
        if(key==GLFW.GLFW_KEY_C){
            editPin();
            return true;
        }
        if(key==GLFW.GLFW_KEY_B){toggleSurface();return true;}
        if(key==GLFW.GLFW_KEY_DELETE){
            clearSelection();return true;
        }
        if(key==GLFW.GLFW_KEY_R||key==GLFW.GLFW_KEY_SPACE){recenter();return true;}
        if(Tactical.mapKey(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    private void toggleSurface(){
        flat=!flat;
        rebuild();
    }
    private void cycleFilter(){
        filter=(filter+1)%4;
        first=0;enemyTab=filter==3;friendly=cardEntity=null;previewType=null;
        sample();
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0){
            if(ui.launch().hit(x,y)){fireSelected();return true;}
            if(ui.action(0).hit(x,y)){editPin();return true;}
            if(ui.action(1).hit(x,y)){clearSelection();return true;}
            if(ui.action(2).hit(x,y)){cycleStore(false);return true;}
            if(ui.filter().hit(x,y)){cycleFilter();return true;}
            if(ui.layer().hit(x,y)){toggleSurface();return true;}
            for(int i=0;i<3;i++)if(ui.zoom(i).hit(x,y)){
                if(i==2)recenter();
                else goal=Math.clamp(goal*(i==0?.8:1.25),32,FlightScale.pinRange(plane.variant));
                return true;
            }
            for(int i=0;i<plane.systems.slots.length;i++){
                if(ui.slot(i,plane.systems.slots.length).hit(x,y)){
                    if(!operator(plane,minecraft.player))return true;
                    Tactical.send(Avionics.SLOT,i,0,0);
                    friendly=null;previewType=plane.systems.slots[i].id;preview.reset();
                    return true;
                }
            }
        }
        if(inside(x,y))for(int i=0;i<3;i++)if(ui.zoom(i).hit(x,y))return true;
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
                    Tactical.watch(plane,dot.id());
                    onClose();
                    return true;
                }
                friendly=null;
                String type = FlightScale.label(dot.kind());
                previewType = dot.kind()==0||"amw_missile".equals(type) ? null : type;
                if (enemyTab && dot.selectable() && button == 0 && operator(plane,minecraft.player)) {
                    toggleContact(dot.id());
                } else {
                    followSelectedContact = false;
                }
                dragX=dot.x()-plane.getX();dragZ=dot.z()-plane.getZ();goal=Math.max(512,defaultRadius());
            }
            return true;
        }
        if (cardAt(x,y)) {
            if(button==0 && y<top+14){
                var types=java.util.Arrays.stream(plane.systems.slots).map(w->w.id).toList();
                int step=x>=panel+panelWidth-29 && x<panel+panelWidth-15 ? -1 : 1;
                previewType=types.get(Math.floorMod(types.indexOf(selectedType())+step,types.size()));
                friendly=null;
                preview.reset();
                return true;
            }
            if (button == 0) preview.press();
            if (button == 1) {
                if (Missile.tracked(cardEntity) && contacts.contains(cardEntity) && !hasShiftDown()) {
                    openCamera(cardEntity);
                } else preview.reset();
            }
            return true;
        }
        if(inside(x,y) && (button==0 || button==1)) {
            Entity own=nearest(x,y);
            if(Missile.tracked(own) && (button==1 || !enemyTab)) {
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
        if((button==0 || button==1) && inside(x,y)){
            // Match drawRemote's edge projection, including unloaded missiles.
            Dot pick=null;
            double best=81;
            for(var dot:remoteIcons){
                if(dot.kind()<0){
                    if(button!=1)continue;
                }else if(!dot.selectable()||!operator(plane,minecraft.player))continue;
                Entity local=plane.level().getEntity(dot.id());
                if(local!=null&&(contacts.contains(local)||hostile.contains(local)))continue;
                var track=sampleTrack(dot);
                double dx=track.x-centerX,dz=track.z-centerZ;
                double scale=MapPanel.edgeScale(dx,dz,radius);
                int px=left+project(dx*scale),py=top+project(dz*scale);
                double dist=(x-px)*(x-px)+(y-py)*(y-py);
                if(dist<best){best=dist;pick=dot;}
            }
            if(pick!=null){
                if(pick.kind()<0){Tactical.watch(plane,pick.id());onClose();}
                else toggleContact(pick.id());
                return true;
            }
            Entity hit=iconAt(x,y);
            if(hit!=null&&operator(plane,minecraft.player)){
                toggleContact(hit.getId());
                return true;
            }
        }
        if(button==1 && inside(x,y) && nearest(x,y)==null){
            MapPin point=mapPin(x,y);
            if(validPin(point))Tactical.send(Avionics.WAYPOINT,point.x(),Integer.MIN_VALUE,point.z());
            return true;
        }
        if(button==0 && inside(x,y)){dragging=true;moved=false;downX=x;downY=y;return true;}
        if(!inPanel(x,y)||(button!=0&&button!=1))return super.mouseClicked(x,y,button);
        Entity p=rowAt(x,y);
        if (p != null) openCamera(p);
        return true;
    }

    private void openCamera(Entity entity) {
        if (entity.isRemoved() || entity.level() != plane.level()) return;
        if(Missile.kh59(entity)&&contacts.contains(entity)&&!hasShiftDown()){
            minecraft.setScreen(new ru.player.cruisemissiles.client.gui.Kh59SeekerScreen(entity.getId(),this));
            return;
        }
        if(cruise(entity) && minecraft.player!=null)
            minecraft.player.displayClientMessage(friendlyLabel(entity),true);
        Tactical.watch(plane,entity.getId());
        onClose();
    }
    private void key(GuiGraphics g,Rect r,String label,boolean on,boolean enabled,int mx,int my){
        control(g,r.x(),r.y(),r.w(),r.h(),label,on,r.hit(mx,my),enabled);
    }

    private void instruments(GuiGraphics g,int mx,int my){
        var s=plane.systems;
        boolean pilot=operator(plane,minecraft.player);
        if(ui.rail()>0){
            int x=ui.start(),w=ui.rail();
            g.fill(x,ui.head(),x+w,ui.head()+17,DARK);
            g.fill(x,ui.head()+16,x+w,ui.head()+17,ACCENT);
            center(g,FlightBlocks.NAMES[plane.variant],x,ui.head()+5,w,ACCENT);
            box(g,x,top,w,size,PANEL,LINE);
            text(g,tr("stores"),x+6,top+6,WHITE);
            right(g,"Y",x+w-6,top+6,GOLD);
            int y=top+21+32*s.slots.length;
            g.fill(x+5,y,x+w-5,y+1,LINE);
            text(g,tr("speed"),x+6,y+6,GREY);
            right(g,plane.speed()+" "+tr("kmh"),x+w-6,y+6,WHITE);
            text(g,tr("alt"),x+6,y+18,GREY);
            right(g,plane.getBlockY()+" "+tr("metres"),x+w-6,y+18,WHITE);
            if(top+size-y>=44){
                text(g,tr("fuel"),x+6,y+30,GREY);
                right(g,Math.round(s.fuel)+"%",x+w-6,y+30,WHITE);
                bar(g,x+6,y+42,w-12,s.fuel/100,s.fuel<15?RED:ACCENT);
            }
            if(top+size-y>84){
                text(g,tr("target"),x+6,y+54,CYAN);
                String coords=s.gunMode?"GUN":s.weapon().ground()?Tactical.pos(s.target):s.locked<0?"—":"#"+s.locked;
                text(g,fit(coords,w-12),x+6,y+67,GOLD);
            }
            if(top+size-y>114){
                text(g,"NAV",x+6,y+86,CYAN);
                text(g,fit(Tactical.pos(s.waypoint),w-12),x+6,y+99,WHITE);
            }
        }
        for(int i=0;i<s.slots.length;i++){
            var r=ui.slot(i,s.slots.length);
            store(g,s,i,r.x(),r.y(),r.w(),r.h(),pilot && r.hit(mx,my));
        }
        key(g,ui.filter(),"F  /  "+Component.translatable("flightblocks.filter."+filter).getString(),filter!=0,true,mx,my);
        key(g,ui.layer(),"B  "+tr(flat?"surface":"terrain"),flat,true,mx,my);
        key(g,ui.action(0),"C  XYZ",false,true,mx,my);
        key(g,ui.action(1),"Del  "+tr("clear"),false,true,mx,my);
        String stores=Tactical.keyLabel(89)+"  "+(s.gunMode?"GUN":s.weapon().shortName()+" ×"+s.selectedTotal());
        if(font.width(stores)>ui.action(2).w()-4)stores=s.gunMode?"GUN":s.weapon().shortName()+" ×"+s.selectedTotal();
        key(g,ui.action(2),stores,false,pilot,mx,my);
        String reason=blocked();
        String launch=tr("fire")+" / "+(s.gunMode?"GUN":typed(s,s.selected));
        Rect fire=ui.launch();
        if(reason==null){
            g.fill(fire.x(),fire.y(),fire.x()+fire.w(),fire.y()+fire.h(),
                fire.hit(mx,my)?0xffbb443a:0xff862e29);
            center(g,launch,fire.x(),fire.y()+5,fire.w(),WHITE);
        }else key(g,fire,tr(reason),false,false,mx,my);
    }

    private void bearing(GuiGraphics g,int cx,int cy,double yaw){
        double radians=Math.toRadians(yaw);
        double dx=-Math.sin(radians),dy=Math.cos(radians);
        for(int i=0;i<=10;i++){
            int x=(int)Math.round(cx+dx*(7-i)),y=(int)Math.round(cy+dy*(7-i));
            int a=(int)Math.round(dy*i*.55),b=(int)Math.round(-dx*i*.55);
            g.fill(x+a-1,y+b-1,x+a+2,y+b+2,FIELD);
            g.fill(x-a-1,y-b-1,x-a+2,y-b+2,FIELD);
        }
        for(int i=0;i<=10;i++)for(int sign=-1;sign<=1;sign+=2){
            int x=(int)Math.round(cx+dx*(7-i)+dy*i*.55*sign);
            int y=(int)Math.round(cy+dy*(7-i)-dx*i*.55*sign);
            g.fill(x,y,x+2,y+2,ACCENT);
        }
    }

    @Override public void render(GuiGraphics g,int x,int y,float partial){
        backdrop(g,width,height);
        instruments(g,x,y);
        g.renderOutline(left-1,top-1,size+2,size+2,LINE);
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
            g.fill(k,top,k+1,top+size,0x48dedad1);
        }
        for(double wz=Math.ceil((centerZ-radius)/step)*step;wz<centerZ+radius;wz+=step){
            int k=top+(int)((wz-centerZ+radius)*size/(2*radius));
            g.fill(left,k,left+size,k+1,0x48dedad1);
        }
        // The labels and the cursor share the same world grid, even across X/Z zero.
        double stride=step*size/(radius*2);
        if(stride>=17){
            for(double wx=Math.floor((centerX-radius)/step)*step;wx<centerX+radius;wx+=step){
                int px=left+(int)((wx+step*.5-centerX+radius)*size/(2*radius));
                if(px<left+13||px>left+size-26||Math.abs(px-left-size/2)<14)continue;
                g.drawCenteredString(font,MapPixels.column(wx,step),px,top+3,WHITE);
            }
            for(double wz=Math.floor((centerZ-radius)/step)*step;wz<centerZ+radius;wz+=step){
                int py=top+(int)((wz+step*.5-centerZ+radius)*size/(2*radius));
                if(py<top+14||py>top+size-27)continue;
                g.drawString(font,MapPixels.row(wz,step),left+4,py-4,WHITE);
            }
        }
        int cx=mx(plane),cy=my(plane);
        g.fill(left+size/2-7,top,left+size/2+7,top+13,GLASS);
        g.drawString(font,Component.translatable("flightblocks.map.north"),left+size/2-3,top+3,0xffffffff);
        g.fill(left+3,top+size-22,left+12+Math.max(32,(int)(step*size/(2*radius))),top+size-3,GLASS);
        g.fill(left+7,top+size-8,left+7+(int)(step*size/(2*radius)),top+size-7,WHITE);
        g.drawString(font,Component.translatable("flightblocks.map.scale",(int)step),left+7,top+size-19,WHITE);
        g.enableScissor(left,top,left+size,top+size);
        var systems=plane.systems;
        boolean route=pin!=null&&!navPin&&!systems.gunMode&&LaunchCourse.required(systems.weapon());
        int markerColor=GOLD;
        int px=pin==null?0:left+project(pin.x()+.5-centerX);
        int py=pin==null?0:top+project(pin.z()+.5-centerZ);
        if(route){
            boolean confirmed=pin.y()!=null&&systems.target!=null&&
                systems.target.equals(new BlockPos(pin.x(),pin.y(),pin.z()));
            if(confirmed&&LaunchCourse.allows(systems.weapon(),plane,systems.target))markerColor=FlightHud.GREEN;
            double scale=size/(2*radius);
            var path=HudLayout.clip((center.x-centerX)*scale,(center.z-centerZ)*scale,
                (pin.x()+.5-centerX)*scale,(pin.z()+.5-centerZ)*scale,size/2.-6);
            if(path!=null){
                int ox=left+size/2,oy=top+size/2;
                cx=ox+Math.round(path.start().x());cy=oy+Math.round(path.start().y());
                px=ox+Math.round(path.end().x());py=oy+Math.round(path.end().y());
                new HudInk(g).stroke(cx,cy,px,py,markerColor);
            }
        }
        bearing(g,cx,cy,plane.getYRot());
        BlockPos wp=plane.systems.waypoint;
        if(wp!=null){
            int wx=left+project(wp.getX()+.5-centerX), wz=top+project(wp.getZ()+.5-centerZ);
            if(wx>=left+7 && wx<left+size-7 && wz>=top+7 && wz<top+size-7){
                g.renderOutline(wx-6,wz-6,13,13,CYAN);
                g.drawCenteredString(font,"NAV",wx,wz-16,CYAN);
            }
        }
        if (pin != null) {
            g.renderOutline(px-5,py-5,11,11,markerColor);
            g.fill(px-1,py-1,px+2,py+2,markerColor);
        }
        g.disableScissor();
        var hover=inPanel(x,y)?rowAt(x,y):inside(x,y)?nearest(x,y):null;
        drawList(g,hover,x,y);
        g.enableScissor(left,top,left+size,top+size);
        try {
            used=0;
            drawRemote(g);
            for (var contact : contacts) {
                if (!contact.isRemoved()) drawContact(g,contact,contact==hover || contact==friendly);
                if(contact==friendly && !contact.isRemoved())
                    g.renderOutline(mx(contact)-7,my(contact)-7,15,15,ACCENT);
            }
            for(var entity:hostile){
                if(entity.isRemoved() || !entity.isAlive())continue;

                int u=mx(entity),v=my(entity);
                if (!inside(u, v)) {
                    drawContact(g, entity, false);
                    continue;
                }
                for(int j=-5;j<=5;j++){
                    int w=5-Math.abs(j);
                    g.fill(u-w,v+j,u+w+1,v+j+1,RED);
                }
                g.fill(u-1,v-2,u+2,v+3,0xff391524);
                drawLabel(g,u,v,contactType(entity),RED);
                if(entity==selectedContact)g.renderOutline(u-7,v-7,15,15,GOLD);
            }
            flushLabels(g);
        } finally {
            g.disableScissor();
        }
        var status=hover==null?Component.translatable("flightblocks.map.count",ownCount(),Math.round(radius)):hover.getName();

        if(pin!=null && hover==null)status=Component.translatable(pin.y()==null ? (heightFailed?"flightblocks.map.pin_xz":"flightblocks.map.wait_height") : "flightblocks.map.pin_coordinates",pin.coordinates());
        Entity under=inside(x,y)?iconAt(x,y):null;
        if(under!=null)status=Component.translatable(under==selectedContact?"flightblocks.map.clear_contact":"flightblocks.map.select_contact",under.getName());
        Entity info=cruise(hover) && !enemyTab ? hover : (hover==null && under==null ? friendly : null);
        if(cruise(info))status=info.getName().copy().append(" · ").append(friendlyLabel(info));
        if (cardAt(x,y)) {
            String hint = Missile.tracked(cardEntity) ? "flightblocks.preview.follow" : "flightblocks.preview.controls";
            status = Component.translatable(hint);
        }
        if(ui.layer().hit(x,y))status=Component.translatable("flightblocks.map.layer");
        if(ui.launch().hit(x,y) && blocked()==null)status=Component.translatable("flightblocks.map.launch").append("   "+(plane.systems.gunMode?"GUN":typed(plane.systems,plane.systems.selected)));
        for(int i=0;i<plane.systems.slots.length;i++){
            if(ui.slot(i,plane.systems.slots.length).hit(x,y))
                status=Component.literal(name(plane.systems.slots[i])+"   /   "+tr(operator(plane,minecraft.player)?"loadHint":"crew"));
        }
        for(int i=0;i<3;i++){
            if(ui.zoom(i).hit(x,y))status=Component.literal(tr(i==0?"in":i==1?"out":"center"));
            key(g,ui.zoom(i),i==0?"+":i==1?"−":"R",false,true,x,y);
        }
        Component footer=Component.translatable("flightblocks.map.scale",Math.round(radius));
        if (inside(x, y)) {
            MapPin point = mapPin(x, y);
            BlockPos surface = surfacePoint(minecraft.level, point);
            String elevation = surface == null ? "—" : Integer.toString(surface.getY());
            if(surface==null){
                if(pin!=null && pin.y()!=null && point.x()==pin.x() && point.z()==pin.z())elevation=pin.y().toString();
            }
            footer = Component.translatable("flightblocks.map.cursor_coordinates",
                point.x(), elevation, point.z());
        }
        String readout=footer.getString();
        if(inside(x,y) && stride>=17){
            var cell=mapPin(x,y);
            readout=MapPixels.row(cell.z(),step)+MapPixels.column(cell.x(),step)+"   "+readout;
        }
        int len=Math.min(font.width(readout),ui.end()-ui.start()-60);
        int yStatus=ui.foot()-12;
        text(g,fit(status.getString(),ui.end()-ui.start()-len-10),ui.start(),yStatus,GREY);
        right(g,fit(readout,len),ui.end(),yStatus,GOLD);
    }
}
