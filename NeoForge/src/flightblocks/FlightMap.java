package flightblocks;

import com.atsuishio.superbwarfare.entity.projectile.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.*;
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
    static final KeyMapping KEY = new KeyMapping("key.flightblocks.map", GLFW.GLFW_KEY_J, "key.categories.flightblocks");
    private static Entity follow;
    private static FlightPlane source;
    private static CameraType previous;
    private final FlightPlane plane;
    private final List<Entity> contacts = new ArrayList<>();
    private int radius=128, size, left, top, refresh;
    private double centerX,centerZ;
    private static final int ROW=26;
    private int panel, panelWidth, first, rows;
    private final int[][] terrain=new int[48][48];

    private FlightMap(FlightPlane plane) {
        super(Component.translatable("flightblocks.map.title"));
        this.plane=plane;
    }
    @Override public boolean isPauseScreen(){return false;}

    static boolean active(){return follow!=null;}
    static boolean tracking(FlightPlane p) {
        return source==p && follow!=null && !follow.isRemoved() && p.level()==follow.level();
    }
    private static Vec3 heading() {
        Vec3 velocity=follow.getDeltaMovement();
        return velocity.lengthSqr()<.0001 ? follow.getLookAngle() : velocity.normalize();
    }
    static Vec3 camera(float partial) {
        Vec3 d=heading();
        Vec3 up=new Vec3(0,1,0).subtract(d.scale(d.y)).normalize();
        return follow.getPosition(partial).subtract(d.scale(5.5)).add(up.scale(1.45));
    }
    static Vec2 rotation() {
        Vec3 d=heading();
        return new Vec2((float)Math.toDegrees(Math.atan2(-d.x,d.z)),
            (float)Math.clamp(10-Math.toDegrees(Math.asin(Math.clamp(d.y,-1,1))),-89,89));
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
        if(follow!=null && (p==null || !tracking(p) || mc.options.getCameraType()!=CameraType.THIRD_PERSON_BACK))
            stop(mc);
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
        sample();
    }
    @Override public void tick(){
        if(++refresh%5==0)sample();
    }
    private void sample(){
        var level=minecraft.level;
        contacts.clear();
        if(level==null)return;
        centerX=plane.getX();centerZ=plane.getZ();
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
        for(int x=0;x<48;x++)for(int z=0;z<48;z++){
            int wx=(int)Math.floor(centerX+((x+.5)/24-1)*radius);
            int wz=(int)Math.floor(centerZ+((z+.5)/24-1)*radius);
            int color=0xff162432;
            if(level.hasChunkAt(new BlockPos(wx,0,wz))){
                int y=level.getHeight(Heightmap.Types.WORLD_SURFACE,wx,wz)-1;
                BlockPos pos=new BlockPos(wx,y,wz);
                int rgb=level.getBlockState(pos).getMapColor(level,pos).col;
                if(rgb!=0)color=0xff000000|((rgb&0xfefefe)>>1);
            }
            terrain[x][z]=color;
        }
    }
    private int mx(Entity e){return left+size/2+(int)Math.clamp((e.getX()-centerX)*size/(2*radius),5-size/2,size/2-5);}
    private int my(Entity e){return top+size/2+(int)Math.clamp((e.getZ()-centerZ)*size/(2*radius),5-size/2,size/2-5);}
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
            g.fill(panel+3,y,panel+panelWidth-5,y+ROW-2,selected?0xff345670:0xff1d3649);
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
        radius=Math.clamp(dy>0?radius/2:radius*2,32,1024);sample();return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(KEY.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button!=1 && !(button==0 && inPanel(x,y)))return super.mouseClicked(x,y,button);
        Entity p=inPanel(x,y)?rowAt(x,y):nearest(x,y);
        if(p!=null){
            follow=p;source=plane;previous=minecraft.options.getCameraType();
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
        for(int u=0;u<48;u++)for(int v=0;v<48;v++)
            g.fill(left+u*size/48,top+v*size/48,left+(u+1)*size/48,top+(v+1)*size/48,terrain[u][v]);
        for(int i=1;i<8;i++){
            int k=i*size/8;
            g.fill(left+k,top,left+k+1,top+size,0x4090c5d5);
            g.fill(left,top+k,left+size,top+k+1,0x4090c5d5);
        }
        int cx=left+size/2,cy=top+size/2;
        g.drawString(font,"N",cx-3,top+3,0xffffffff);
        g.fill(cx-6,cy-1,cx+7,cy+2,0xff78f8ff);
        g.fill(cx-1,cy-6,cx+2,cy+7,0xff78f8ff);
        var hover=inPanel(x,y)?rowAt(x,y):nearest(x,y);
        drawList(g,hover);
        for(var p:contacts)if(!p.isRemoved()){
            int u=mx(p),v=my(p);
            g.fill(u-4,v-4,u+5,v+5,0xff101724);
            g.fill(u-3,v-3,u+4,v+4,p==hover?0xffffffff:0xffffae47);
        }
        g.drawCenteredString(font,hover==null?Component.translatable("flightblocks.map.count",contacts.size(),radius):hover.getName(),width/2,height-26,0xffffda8b);
        g.drawCenteredString(font,Component.translatable("flightblocks.map.hint"),width/2,height-13,0xffc7dae8);
    }
}
