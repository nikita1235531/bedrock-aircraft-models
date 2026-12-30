package flightblocks;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** The two screens of the commander: air picture on the left, target and ammunition on the right. */
final class StationPanel {
    static final int SIZE=128,W=48,H=34;
    /** Rows below this offset show the screens of a vehicle somebody else sits in. */
    static final float IDLE=.5f;
    private static final int BACK=0x07130c,GRID=0x17452a,RING=0x2b6e40,TEXT=0x86e59a,DIM=0x4a8a5c,OCHRE=0xe0b050,RED=0xff5a46,WHITE=0xe8f4e8;
    private static final StationPanel INSTANCE=new StationPanel();
    private final int[] pixels=new int[SIZE*SIZE];
    private DynamicTexture texture;
    private ResourceLocation id;
    private int vehicle=-1,tick=-1;
    private int left,top;

    static ResourceLocation texture(){return INSTANCE.bind();}
    static void update(Vehicle v){INSTANCE.paint(v);}
    private ResourceLocation bind(){
        if(texture==null){
            texture=new DynamicTexture(SIZE,SIZE,false);
            id=FlightBlocks.id("dynamic/station_panel");
            Minecraft.getInstance().getTextureManager().register(id,texture);
            Arrays.fill(pixels,BACK);
            for(int side=0;side<2;side++){
                page(side,64);
                frame();
                centered(tr("standby"),13,DIM);
            }
            upload();
        }
        return id;
    }
    private void paint(Vehicle v){
        bind();
        if(vehicle==v.getId()&&tick==v.tickCount)return;
        vehicle=v.getId();tick=v.tickCount;
        page(0,0);frame();scope(v);
        page(1,0);frame();target(v);
        upload();
    }
    private void upload(){
        NativeImage image=texture.getPixels();
        for(int y=0;y<SIZE;y++)for(int x=0;x<2*W;x++){
            int c=pixels[y*SIZE+x];
            image.setPixelRGBA(x,y,0xff000000|(c&255)<<16|c&0xff00|c>>>16&255);
        }
        texture.upload();
    }

    // ---- Drawing. Coordinates count from the corner of the current page and are cut at its edge.
    private void page(int side,int y){left=side*W;top=y;}
    private void dot(int x,int y,int color){if(x>=0&&y>=0&&x<W&&y<H)pixels[(top+y)*SIZE+left+x]=color;}
    private void fill(int x,int y,int w,int h,int color){for(int j=y;j<y+h;j++)for(int i=x;i<x+w;i++)dot(i,j,color);}
    private void frame(){fill(0,0,W,H,BACK);}
    private void line(double x,double y,double u,double v,int color){
        int n=(int)Math.ceil(Math.max(Math.abs(u-x),Math.abs(v-y)));
        for(int i=0;i<=n;i++)dot((int)Math.round(x+(u-x)*i/Math.max(1,n)),(int)Math.round(y+(v-y)*i/Math.max(1,n)),color);
    }
    private void circle(int x,int y,double r,int color){
        int n=(int)Math.ceil(r*7);
        for(int i=0;i<n;i++)dot(x+(int)Math.round(Math.cos(i*Math.PI*2/n)*r),y+(int)Math.round(Math.sin(i*Math.PI*2/n)*r),color);
    }
    private void box(int x,int y,int w,int h,int color){fill(x,y,w,1,color);fill(x,y+h-1,w,1,color);fill(x,y,1,h,color);fill(x+w-1,y,1,h,color);}
    private static String plain(Component c){return c.getString().toUpperCase(Locale.ROOT);}
    private static String tr(String key){return plain(Component.translatable("flightblocks.panel."+key));}
    private static int width(String s){return s.length()*6-1;}
    private void text(String s,int x,int y,int color){
        for(int i=0;i<s.length();i++,x+=6){
            long bits=PanelPixels.glyph(s.charAt(i));
            for(int col=4;col>=0;col--,bits>>>=8)for(int row=0;row<7;row++)if((bits>>row&1)!=0)dot(x+col,y+row,color);
        }
    }
    private void centered(String s,int y,int color){text(s,(W-width(s))/2,y,color);}
    private void right(String s,int y,int color){text(s,W-1-width(s),y,color);}

    // ---- Pages
    // Few and large pixels: the screens stand to the side of the driver and have to be readable from there.
    private void scope(Vehicle v){
        int x=17,y=17,r=15;
        double range=FleetScope.fit(v);
        if(!v.armed()){
            circle(W/2,y,r,GRID);
            String word=tr(v.lift()<40?"folded":"radar_off");
            fill((W-width(word))/2-1,y-5,width(word)+2,11,BACK);
            centered(word,y-3,OCHRE);
            return;
        }
        circle(x,y,r,RING);circle(x,y,r*.5,GRID);
        double sweep=Math.toRadians(v.scan);
        for(int i=0;i<12;i++){
            double a=sweep-i*.05;
            int level=0x60-i*7;
            line(x+Math.sin(a)*2,y-Math.cos(a)*2,x+Math.sin(a)*(r-1),y-Math.cos(a)*(r-1),(level/4)<<16|(0x30+level)<<8|level/2);
        }
        double aim=Math.toRadians(v.getYRot()+v.seenTurret);
        line(x,y,x-Math.sin(aim)*5,y+Math.cos(aim)*5,WHITE);
        int count=0,hostile=0;
        for(var t:FleetScope.tracks(v)){
            count++;if(t.hostile())hostile++;
            Vec3 p=t.pos().subtract(v.position());
            double dx=p.x*r/range,dz=p.z*r/range;
            if(dx*dx+dz*dz>r*r)continue;
            boolean chosen=t.id()==v.target();
            fill(x+(int)Math.round(dx)-1,y+(int)Math.round(dz)-1,chosen?3:2,chosen?3:2,chosen?RED:t.friend()?TEXT:t.hostile()?OCHRE:DIM);
        }
        right(""+count,4,TEXT);
        fill(W-9,16,6,1,GRID);
        right(""+hostile,21,hostile>0?RED:DIM);
    }
    private void target(Vehicle v){
        var t=v.armed()?FleetScope.track(v,v.target()):null;
        if(t==null){
            box(W/2-6,3,13,13,GRID);fill(W/2,6,1,7,DIM);fill(W/2-3,9,7,1,DIM);
            centered(tr(v.armed()?"no_target":"no_picture"),18,DIM);
        }else{
            Vec3 d=t.pos().subtract(v.position());
            var spec=v.air.spec;
            boolean ready=v.rounds()>0&&d.length()>=spec.near()&&d.length()<=spec.reach();
            String name=plain(FleetScope.name(t));
            text(name.length()>8?name.substring(0,8):name,1,1,t.friend()?TEXT:RED);
            text(tr("range"),1,10,DIM);right(""+Math.round(d.length()),10,ready?TEXT:OCHRE);
            text(tr("height"),1,19,DIM);right(""+Math.round(d.y),19,WHITE);
        }
        int n=v.slots(),full=v.air.spec.shells(),y=full>0?28:29;
        for(int i=0;i<n;i++)fill(1+i*46/n,y,Math.max(1,46/n-1),full>0?3:4,i<v.rounds()?OCHRE:GRID);
        if(full>0){fill(1,32,46,1,GRID);fill(1,32,46*v.shells()/full,1,v.shells()<200?RED:TEXT);}
    }
}
