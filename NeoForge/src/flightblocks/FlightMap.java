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
    private static Projectile follow;
    private static FlightPlane source;
    private static CameraType previous;
    private final FlightPlane plane;
    private final List<Projectile> contacts = new ArrayList<>();
    private int radius=128, size, left, top, refresh;
    private double centerX,centerZ;
    private final int[][] terrain=new int[48][48];

    private FlightMap(FlightPlane plane) {
        super(Component.translatable("flightblocks.map.title"));
        this.plane=plane;
    }
    @Override public boolean isPauseScreen(){return false;}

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
        size=Math.max(48,Math.min(width-24,height-58));left=(width-size)/2;top=25;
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
            if(!(e instanceof Projectile p) || p.isRemoved())continue;
            if(!(p instanceof Agm65Entity || p instanceof SmallRocketEntity || p.getType()==FlightBlocks.STORM.get()))continue;
            Entity owner=p.getOwner();
            if(owner==plane || owner==minecraft.player || (owner!=null && owner.getVehicle()==plane))contacts.add(p);
        }
        contacts.sort(Comparator.comparingInt(p->p.tickCount));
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
    private Projectile nearest(double x,double y){
        Projectile best=null;double dist=100;
        for(var p:contacts){
            double d=Math.pow(mx(p)-x,2)+Math.pow(my(p)-y,2);
            if(!p.isRemoved() && d<dist){best=p;dist=d;}
        }
        return best;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        radius=Math.clamp(dy>0?radius/2:radius*2,32,1024);sample();return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(KEY.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button!=1)return super.mouseClicked(x,y,button);
        Projectile p=nearest(x,y);
        if(p!=null){
            follow=p;source=plane;previous=minecraft.options.getCameraType();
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
        var hover=nearest(x,y);
        for(var p:contacts)if(!p.isRemoved()){
            int u=mx(p),v=my(p);
            g.fill(u-4,v-4,u+5,v+5,0xff101724);
            g.fill(u-3,v-3,u+4,v+4,p==hover?0xffffffff:0xffffae47);
        }
        g.drawCenteredString(font,hover==null?Component.translatable("flightblocks.map.count",contacts.size(),radius):hover.getName(),width/2,height-26,0xffffda8b);
        g.drawCenteredString(font,Component.translatable("flightblocks.map.hint"),width/2,height-13,0xffc7dae8);
    }
}
