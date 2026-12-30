package flightblocks;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Screens of a station: two small ones beside the driver, and three large ones for the operators of the Pantsir. */
final class StationPanel {
    static final int SIZE=256,W=48,H=34,BW=84,BH=57,BIG=128;
    /** Rows below this offset show the screens of a vehicle somebody else sits in. */
    static final float IDLE=.25f;
    private static final int BACK=0x07130c,GRID=0x17452a,RING=0x2b6e40,TEXT=0x86e59a,DIM=0x4a8a5c,OCHRE=0xe0b050,RED=0xff5a46,WHITE=0xe8f4e8;
    private static final StationPanel INSTANCE=new StationPanel();
    private final int[] pixels=new int[SIZE*SIZE];
    private DynamicTexture texture;
    private ResourceLocation id;
    private int vehicle=-1,tick=-1;
    private int left,top,wide=W,high=H;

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
            for(int n=0;n<3;n++){big(n,BIG+64);desk();fill(5,8,BW-10,BH-16,BLACK);centered(tr("standby"),25,DIM);}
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
        if(v.places()>0){
            big(0,BIG);overview(v);
            big(1,BIG);camera(v);
            big(2,BIG);weapons(v);
        }
        upload();
    }
    private void upload(){
        NativeImage image=texture.getPixels();
        for(int y=0;y<SIZE;y++)for(int x=0;x<3*BW;x++){
            int c=pixels[y*SIZE+x];
            image.setPixelRGBA(x,y,0xff000000|(c&255)<<16|c&0xff00|c>>>16&255);
        }
        texture.upload();
    }

    // ---- Drawing. Coordinates count from the corner of the current page and are cut at its edge.
    private void page(int side,int y){left=side*W;top=y;wide=W;high=H;}
    private void big(int side,int y){left=side*BW;top=y;wide=BW;high=BH;}
    private void dot(int x,int y,int color){if(x>=0&&y>=0&&x<wide&&y<high)pixels[(top+y)*SIZE+left+x]=color;}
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
    private void centered(String s,int y,int color){text(s,(wide-width(s))/2,y,color);}
    private void right(String s,int y,int color){text(s,wide-1-width(s),y,color);}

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
    // ---- The operators: grey desks with dark windows, one duty for every seat.
    private static final int DESK=0xa7b0ab,EDGE=0x79837e,BUTTON=0xd6dcd6,BLACK=0x0c1312,INK=0x26302d,BLUE=0x2f55a8;
    private void desk(){
        fill(0,0,BW,BH,DESK);fill(0,0,BW,4,EDGE);fill(0,BH-4,BW,4,EDGE);
        for(int i=0;i<5;i++)fill(2+i*7,1,5,2,i==1?BLUE:BUTTON);
    }
    private void number(String s,int y,int color){fill(BW-26,y-1,25,9,BUTTON);text(s,BW-2-width(s),y,color);}
    private static String state(Vehicle v){return tr(!v.healthy()?"broken":v.lift()<40?"folded":!v.armed()?"radar_off":v.target()>=0?"lock":"search");}
    /** Air picture: a round dark scope, counts and range beside it. */
    private void overview(Vehicle v){
        desk();
        int x=29,y=29,r=23;
        for(int j=-r;j<=r;j++)for(int i=-r;i<=r;i++)if(i*i+j*j<=r*r)dot(x+i,y+j,BLACK);
        circle(x,y,r,RING);circle(x,y,r*.66,GRID);circle(x,y,r*.33,GRID);
        for(int k=1;k<r;k+=2){dot(x+k,y,GRID);dot(x-k,y,GRID);dot(x,y+k,GRID);dot(x,y-k,GRID);}
        if(!v.armed()){
            String word=state(v);
            fill(x-width(word)/2-2,y-5,width(word)+4,11,BLACK);text(word,x-width(word)/2,y-3,OCHRE);
        }else{
            double sweep=Math.toRadians(v.scan),range=FleetScope.fit(v);
            for(int i=0;i<16;i++){
                double a=sweep-i*.045;
                int level=0x78-i*7;
                line(x+Math.sin(a)*2,y-Math.cos(a)*2,x+Math.sin(a)*(r-1),y-Math.cos(a)*(r-1),(level/5)<<16|(0x22+level)<<8|level/2);
            }
            double aim=Math.toRadians(v.getYRot()+v.seenTurret);
            line(x,y,x-Math.sin(aim)*8,y+Math.cos(aim)*8,WHITE);
            int count=0,hostile=0;
            for(var t:FleetScope.tracks(v)){
                count++;if(t.hostile())hostile++;
                Vec3 p=t.pos().subtract(v.position());
                double dx=p.x*r/range,dz=p.z*r/range;
                if(dx*dx+dz*dz>(r-1)*(r-1))continue;
                int px=x+(int)Math.round(dx),py=y+(int)Math.round(dz);
                boolean chosen=t.id()==v.target();
                if(chosen)box(px-3,py-3,7,7,WHITE);
                fill(px-1,py-1,chosen?3:2,chosen?3:2,chosen?RED:t.friend()?TEXT:t.hostile()?OCHRE:DIM);
                double run=Math.hypot(t.motion().x,t.motion().z);
                if(run>.05)line(px,py,px+t.motion().x/run*4,py+t.motion().z/run*4,chosen?RED:DIM);
            }
            text(tr("range"),BW-26,7,INK);number(range>=1000?Math.round(range/1000)+"K":""+Math.round(range),15,INK);
            text(tr("targets"),BW-26,26,INK);number(""+count,34,INK);
            number(""+hostile,44,hostile>0?0xb02a20:EDGE);
        }
    }
    /** Sight: what the tracking head looks at. */
    private void camera(Vehicle v){
        desk();
        int x0=2,y0=5,w=BW-4,h=BH-10,cx=x0+w/2,cy=y0+h/2-2;
        var t=v.armed()?FleetScope.track(v,v.target()):null;
        for(int j=0;j<h;j++)fill(x0,y0+j,w,1,!v.armed()?BLACK:j<h*.72?0x55605d-(j/4)*0x020202:0x343c39);
        if(!v.armed()){centered(tr("no_picture"),cy-3,DIM);return;}
        for(int i=4;i<13;i++){dot(cx-i,cy,WHITE);dot(cx+i,cy,WHITE);dot(cx,cy-i,WHITE);dot(cx,cy+i,WHITE);}
        text(state(v),x0+1,y0+1,t==null?TEXT:RED);
        if(t==null)return;
        Vec3 d=t.pos().subtract(v.position());
        double distance=d.length();
        int size=(int)Math.clamp(900/Math.max(30,distance),2,9);
        // The nose points the way it crosses the view.
        Vec3 look=new Vec3(-d.z,0,d.x);
        int way=t.motion().dot(look)>=0?1:-1;
        fill(cx-size,cy-Math.max(0,size/5),2*size+1,1+2*(size/5),0xf2f6ee);
        if(size>3){fill(cx-way*size-(way>0?0:size/2),cy-size/2,size/2+1,size/2,0xf2f6ee);}
        dot(cx+way*(size+1),cy,0xffffff);
        int b=size+4;
        for(int sx=-1;sx<=1;sx+=2)for(int sy=-1;sy<=1;sy+=2){fill(cx+sx*b-(sx>0?2:0),cy+sy*b,3,1,RED);fill(cx+sx*b,cy+sy*b-(sy>0?2:0),1,3,RED);}
        String name=plain(FleetScope.name(t));
        text(name.length()>8?name.substring(0,8):name,x0+1,y0+h-8,WHITE);
        String far=distance>=10000?Math.round(distance/1000)+"K":""+Math.round(distance);
        text(far,x0+w-1-width(far),y0+h-8,TEXT);
    }
    /** Tubes as they sit on the turret, belts, and the state of the vehicle. */
    private void weapons(Vehicle v){
        desk();
        fill(2,5,46,BH-10,BLACK);
        if(v.tor()){
            // Two rows of cells on each side of the launcher, seen from above.
            for(int n=0;n<16;n++){
                int out=n<8?0:1,x=n%2==0?27+out*10:14-out*10,y=7+n/2%4*9;
                boolean full=v.battery==null||v.battery.closed(n);
                box(x,y,8,8,full?OCHRE:GRID);
                if(full)fill(x+2,y+2,4,4,OCHRE);
            }
            text(v.rounds()+"/16",9,45,v.rounds()<4?RED:TEXT);
        }else{
            for(int n=0;n<12;n++){
                // The tube with the number n, seen from behind.
                int side=n%2,column=n%4<2?1:0,row=2-n/4,x=side==0?28+column*9:13-column*9,y=9+row*9;
                boolean full=v.battery==null||v.battery.closed(n);
                box(x,y,8,8,full?OCHRE:GRID);
                if(full)fill(x+2,y+2,4,4,OCHRE);
            }
            fill(23,10,3,24,DIM);
            int full=v.air.spec.shells(),n=v.shells();
            fill(5,40,40,3,GRID);fill(5,40,40*n/Math.max(1,full),3,n<200?RED:TEXT);
            text(""+n,5,45,n<200?RED:TEXT);
        }
        text(tr("mode"),51,7,INK);
        String mode=tr(v.fireMode()==2?"auto":v.fireMode()==1?"assist":"manual");
        fill(50,15,33,9,v.fireMode()==2?0xb02a20:BUTTON);text(mode,51,16,v.fireMode()==2?WHITE:INK);
        text(tr("radar"),51,27,INK);fill(76,28,5,5,v.armed()?0x3fae4a:EDGE);
        text(tr("mast"),51,36,INK);fill(76,37,5,5,v.lift()==40?0x3fae4a:v.lift()==0?EDGE:OCHRE);
        text(v.health()+"%",51,45,v.health()<=20?0xb02a20:INK);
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
