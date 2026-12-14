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
    static final KeyMapping FOLD = new KeyMapping("key.flightblocks.fold", GLFW.GLFW_KEY_K, "key.categories.flightblocks");
    static final KeyMapping KEY = new KeyMapping("key.flightblocks.map", GLFW.GLFW_KEY_J, "key.categories.flightblocks");
    private static Entity follow;
    private static FlightPlane source;
    private static CameraType previous;
    private final FlightPlane plane;
    private final List<Entity> contacts = new ArrayList<>();
    private int size, left, top, refresh;
    private double centerX,centerZ;
    private static final int ROW=26;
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
    private long unavailable;
    private static void forget(){
        if(marked!=null && marked.equals(ClientEventHandler.missileLockingPos))ClientEventHandler.missileLockingPos=null;
        marked=null;markedPlane=null;
    }
    private BlockPos surfacePoint(double x,double y){
        if(!inside(x,y) || minecraft.level==null)return null;
        int wx=MapPixels.world(x-left,size,centerX,radius);
        int wz=MapPixels.world(y-top,size,centerZ,radius);
        var level=minecraft.level;
        if(!level.hasChunkAt(new BlockPos(wx,0,wz)))return null;
        int wy=level.getHeight(Heightmap.Types.WORLD_SURFACE,wx,wz)-1;
        if(wy<level.getMinBuildHeight())return null;
        return new BlockPos(wx,wy,wz);
    }
    private void mark(double x,double y){
        var b=surfacePoint(x,y);
        if(b==null){unavailable=System.nanoTime()+1600000000L;return;}
        unavailable=0;marked=b;markedPlane=plane.getUUID();
        // Reuse SBW's vanilla block-position input. No fire action is dispatched.
        ClientEventHandler.missileLockingPos=b;
    }
    private double dragX,dragZ;
    private int hovered=-1;
    private double highlight;

    private FlightMap(FlightPlane plane) {
        super(Component.translatable("flightblocks.map.title"));
        this.plane=plane;
    }
    @Override public boolean isPauseScreen(){return false;}

    static Vec3 shift(Entity e,float partial){
        if(follow!=e || rig.focus==null)return Vec3.ZERO;
        return rig.focus.subtract(new Vec3(e.xOld,e.yOld,e.zOld).lerp(e.position(),partial));
    }
    static boolean active(){return follow!=null;}
    static boolean tracking(FlightPlane p) {
        return source==p && follow!=null && !follow.isRemoved() && p.level()==follow.level();
    }
    private static final ViewRig rig=new ViewRig();
    static Vec3 camera(float partial){rig.update(follow,partial);return rig.eye;}
    static Vec2 rotation(float partial){rig.update(follow,partial);return rig.angles;}
    @SubscribeEvent public static void wheel(net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent ev){
        if(active() && Minecraft.getInstance().screen==null){rig.zoom(ev.getScrollDeltaY());ev.setCanceled(true);}
    }
    @SubscribeEvent public static void fov(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov ev){
        if(active())ev.setFOV(rig.fov());
    }
    @SubscribeEvent public static void resetView(net.neoforged.neoforge.client.event.InputEvent.Key ev){
        if(active() && Minecraft.getInstance().screen==null && ev.getAction()==GLFW.GLFW_PRESS && ev.getKey()==GLFW.GLFW_KEY_R)rig.reset(follow);
    }
    @SubscribeEvent public static void hud(net.neoforged.neoforge.client.event.RenderGuiEvent.Post ev){
        var mc=Minecraft.getInstance();
        if(!active() || !rig.show() || mc.screen!=null || mc.options.hideGui)return;
        var g=ev.getGuiGraphics();
        var label=Component.translatable("flightblocks.camera."+rig.mode.name().toLowerCase(java.util.Locale.ROOT))
            .append("   ·   F5   /   R   /   J");
        int cx=g.guiWidth()/2,half=mc.font.width(label)/2+8;
        g.fill(cx-half,12,cx+half,31,0xd8091c28);
        g.drawCenteredString(mc.font,label,cx,18,0xff9cf3e7);
    }

    private static void stop(Minecraft mc) {
        if(mc.getConnection()!=null)net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FlightLink.Select(-1));
        RemoteView.clear();
        if(previous!=null)mc.options.setCameraType(previous);
        follow=null;source=null;previous=null;
    }

    @SubscribeEvent public static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();
        FlightPlane p=mc.player!=null && mc.player.getVehicle() instanceof FlightPlane v ? v:null;
        VoiceOverlay.resetIfNeeded(p);
        while(FOLD.consumeClick())if(p!=null && mc.screen==null && p.getType()==FlightBlocks.FLANKER.get())
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FlightLink.Fold(p.getId()));
        if(marked!=null && (p==null || !p.getUUID().equals(markedPlane) || !marked.equals(ClientEventHandler.missileLockingPos)))forget();
        if(follow!=null && (p==null || !tracking(p)))stop(mc);
        if(active() && mc.options.getCameraType()!=CameraType.THIRD_PERSON_BACK){
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            rig.cycle(follow);
        }
        if(mc.screen instanceof FlightMap map && map.plane!=p)map.onClose();
        while(KEY.consumeClick()){
            if(p==null || mc.screen!=null)continue;
            if(follow!=null)stop(mc);
            else mc.setScreen(new FlightMap(p));
        }
    }

    @Override protected void init(){
        panelWidth=Math.clamp(width/3,108,162);
        size=Math.max(48,Math.min(width-panelWidth-24,height-58));
        left=(width-size-panelWidth-8)/2;top=25;panel=left+size+8;
        rows=Math.max(1,(size-20)/ROW);
        centerX=plane.getX()+panX;centerZ=plane.getZ()+panZ;
        if(map==null){
            map=new net.minecraft.client.renderer.texture.DynamicTexture(GRID,GRID,false);
            texture=minecraft.getTextureManager().register("flightblocks_map",map);
        }
        sample();
        rebuild();
    }
    @Override public void tick(){
        if(++refresh%2==0)sample();
        if(refresh%15==0 || Math.abs(centerX-originX)+radius>extent || Math.abs(centerZ-originZ)+radius>extent || radius<extent*.42)rebuild();
    }
    private void sample(){
        var level=minecraft.level;
        contacts.clear();
        if(level==null)return;

        for(Entity e:level.entitiesForRendering()){
            if(e.isRemoved())continue;
            String marker=StormEntity.marker(e);
            if(marker!=null && marker.startsWith("flightblocks/"+plane.getUUID()+"/"))contacts.add(e);
            if(!(e instanceof Projectile p))continue;
            if(!(p instanceof Agm65Entity || p instanceof SmallRocketEntity || p.getType()==FlightBlocks.STORM.get()))continue;
            Entity owner=p.getOwner();
            if(owner==plane || owner==minecraft.player || (owner!=null && owner.getVehicle()==plane))contacts.add(p);
        }
        contacts.sort(Comparator.comparingInt(Entity::getId));
        first=Math.clamp(first,0,Math.max(0,contacts.size()-rows));
    }
    @Override public void removed(){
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
            pixels.setPixelRGBA(x,z,color);
        }
        map.upload();
        map.setFilter(true,false);
    }
    private void surface(GuiGraphics g){
        g.fill(left,top,left+size,top+size,0xff101b29);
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
        if(button!=0 || !dragging)return super.mouseDragged(x,y,button,dx,dy);
        if(!moved && Math.hypot(x-downX,y-downY)<3)return true;
        moved=true;
        dragX-=dx*2*radius/size;dragZ-=dy*2*radius/size;
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button){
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
            if(!p.isRemoved() && d<dist){best=p;dist=d;}
        }
        return best;
    }
    private boolean inPanel(double x,double y){
        return x>=panel && x<panel+panelWidth && y>=top && y<top+size;
    }
    private Entity rowAt(double x,double y){
        if(!inPanel(x,y) || y<top+20)return null;
        int row=(int)(y-top-20)/ROW;
        if(row>=rows || first+row>=contacts.size())return null;
        Entity p=contacts.get(first+row);
        return p.isRemoved()?null:p;
    }
    private void drawList(GuiGraphics g,Entity hover){
        g.fill(panel,top,panel+panelWidth,top+size,0xff122434);
        g.drawString(font,Component.translatable("flightblocks.map.list",contacts.size()),panel+6,top+5,0xff96ebf4);
        if(contacts.isEmpty())g.drawString(font,Component.translatable("flightblocks.map.empty"),panel+6,top+26,0xffadc1ce);
        for(int i=0;i<rows && first+i<contacts.size();i++){
            Entity p=contacts.get(first+i);
            if(p.isRemoved())continue;
            int y=top+20+i*ROW;
            boolean selected=hover==p;
            g.fill(panel+3,y,panel+panelWidth-5,y+ROW-2,selected?net.minecraft.util.FastColor.ARGB32.lerp((float)highlight,0xff1d3649,0xff345670):0xff1d3649);
            g.fill(panel+3,y,panel+5,y+ROW-2,selected?0xffffffff:0xffffae47);
            String name=font.plainSubstrByWidth(p.getName().getString(),panelWidth-16);
            g.drawString(font,name,panel+8,y+3,0xfff0f8ff);
            g.drawString(font,Component.translatable("flightblocks.map.distance",p.getId(),Math.round(p.distanceTo(plane))),panel+8,y+14,0xffafccda);
        }
        if(contacts.size()>rows){
            int span=rows*ROW,thumb=Math.max(6,span*rows/contacts.size());
            int y=top+20+(span-thumb)*first/(contacts.size()-rows);
            g.fill(panel+panelWidth-3,y,panel+panelWidth-1,y+thumb,0xff83dbdf);
        }
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(inPanel(x,y)){
            first=Math.clamp(first-(int)Math.signum(dy),0,Math.max(0,contacts.size()-rows));
            return true;
        }
        if(!inside(x,y))return false;
        double next=Math.clamp(goal*Math.pow(.75,dy),32,2048);
        dragX+=(x-left-size*.5)*2*(goal-next)/size;
        dragZ+=(y-top-size*.5)*2*(goal-next)/size;
        goal=next;return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_DELETE){forget();return true;}
        if(key==GLFW.GLFW_KEY_R){dragX=dragZ=0;goal=128;return true;}
        if(KEY.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0 && inside(x,y)){dragging=true;moved=false;downX=x;downY=y;return true;}
        if(button!=1 && !(button==0 && inPanel(x,y)))return super.mouseClicked(x,y,button);
        Entity p=inPanel(x,y)?rowAt(x,y):nearest(x,y);
        if(p!=null){
            follow=p;source=plane;rig.reset(p);previous=minecraft.options.getCameraType();
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FlightLink.Select(p.getId()));
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            onClose();
        }
        return true;
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        g.fill(0,0,width,height,0xdc08111c);
        g.drawCenteredString(font,title,width/2,8,0xffcbf7ff);
        g.fill(left-1,top-1,left+size+1,top+size+1,0xff83dbdf);
        long now=System.nanoTime();
        double ease=lastFrame==0?1:1-Math.exp(-14*Math.clamp((now-lastFrame)*1e-9,0,.2));
        lastFrame=now;partialFrame=partial;
        radius+=(goal-radius)*ease;
        panX+=(dragX-panX)*ease;panZ+=(dragZ-panZ)*ease;
        Vec3 center=plane.getPosition(partial);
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
        g.drawString(font,"N",left+size/2-3,top+3,0xffffffff);
        g.fill(left+7,top+size-8,left+7+(int)(step*size/(2*radius)),top+size-7,0xffd0e9fa);
        g.drawString(font,(int)step+" m",left+7,top+size-19,0xffd0e9fa);
        g.fill(cx-6,cy-1,cx+7,cy+2,0xff78f8ff);
        g.fill(cx-1,cy-6,cx+2,cy+7,0xff78f8ff);
        if(marked!=null){
            double u=(marked.getX()+.5-centerX)*size/(2*radius);
            double v=(marked.getZ()+.5-centerZ)*size/(2*radius);
            if(Math.abs(u)<size*.5-5 && Math.abs(v)<size*.5-5){
                int px=left+size/2+(int)Math.round(u),py=top+size/2+(int)Math.round(v);
                g.renderOutline(px-5,py-5,11,11,0xffffd063);
                g.fill(px-1,py-1,px+2,py+2,0xffffd063);
            }
        }
        var hover=inPanel(x,y)?rowAt(x,y):nearest(x,y);
        int id=hover==null?-1:hover.getId();
        if(id!=hovered){highlight=0;hovered=id;}
        highlight+=(1-highlight)*ease;
        drawList(g,hover);
        for(var p:contacts)if(!p.isRemoved()){
            int u=mx(p),v=my(p);
            g.fill(u-4,v-4,u+5,v+5,0xff101724);
            g.fill(u-3,v-3,u+4,v+4,p==hover?0xffffffff:0xffffae47);
        }
        var cursor=surfacePoint(x,y);
        var status=hover==null?Component.translatable("flightblocks.map.count",contacts.size(),Math.round(radius)):hover.getName();
        if(marked!=null)status=Component.translatable("flightblocks.map.point",marked.toShortString());
        if(cursor!=null && marked==null)status=Component.literal("XYZ   "+cursor.toShortString());
        if(now<unavailable)status=Component.translatable("flightblocks.map.unavailable");
        g.drawCenteredString(font,status,width/2,height-26,0xffffda8b);
        g.drawCenteredString(font,Component.translatable("flightblocks.map.hint"),width/2,height-13,0xffc7dae8);
    }
}
