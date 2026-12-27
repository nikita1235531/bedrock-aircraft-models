package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.Arrays;

/** Local heightfield and screen-space picking buffer. Never requests a chunk. */
final class LaunchTerrain {
    static final int R=Vehicle.GRID_RANGE, W=2*R+1, EMPTY=Integer.MIN_VALUE;
    private final int[] heights=new int[W*W];
    private final int accent;
    final int ox,oy,oz;
    private int row;
    private final int[] colors=new int[W*W];
    private double viewZoom=1,viewX,viewZ,viewYaw,viewPitch=.68,blend;
    private long frame;
    private static double approach(double a,double b,double k){
        return Math.abs(a-b)<.0001?b:a+(b-a)*k;
    }
    private void animate(){
        long now=System.nanoTime();
        if(frame==0){blend=relief?1:0;viewYaw=relief?yaw:0;}
        double dt=Math.min(.08,(now-frame)*1e-9);
        if(frame!=0&&!dirty&&dt<.006)return;
        frame=now;
        double fast=1-Math.exp(-22*dt),slow=1-Math.exp(-13*dt);
        double z=approach(viewZoom,zoom,fast),u=approach(viewX,cx,fast),v=approach(viewZ,cz,fast);
        double f=approach(blend,relief?1:0,slow);
        double target=relief?yaw:0;
        double a=approach(viewYaw,viewYaw+Math.IEEEremainder(target-viewYaw,2*Math.PI),fast);
        double b=approach(viewPitch,pitch,fast);
        if(z!=viewZoom||u!=viewX||v!=viewZ||f!=blend||a!=viewYaw||b!=viewPitch)dirty=true;
        viewZoom=z;viewX=u;viewZ=v;blend=f;viewYaw=a;viewPitch=b;
    }
    double depth(){return blend;}
    double percent(){return viewZoom*100;}
    private DynamicTexture image;
    private ResourceLocation id;
    private int[] hit;
    private int tw,th;
    int x,y,w,h;
    boolean relief,dirty=true;
    double zoom=1,cx,cz,yaw=.65,pitch=.68;
    LaunchTerrain(Vehicle truck,int accent){
        this.accent=accent;
        ox=truck.getBlockX();oy=truck.getBlockY();oz=truck.getBlockZ();
        Arrays.fill(heights,EMPTY);
        scan(40);
    }
    void bounds(int x,int y,int w,int h){
        this.x=x;this.y=y;this.w=w;this.h=h;
        int a=Math.min(800,w*2),b=Math.min(560,h*2);
        if(tw==a&&th==b&&id!=null)return;
        close();
        tw=a;th=b;hit=new int[tw*th];
        image=new DynamicTexture(tw,th,false);
        id=Minecraft.getInstance().getTextureManager().register("flightblocks_relief",image);
        dirty=true;
    }
    void close(){
        if(id!=null)Minecraft.getInstance().getTextureManager().release(id);
        id=null;image=null;
    }
    void scan(int rows){
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        for(int n=0;n<rows;n++){
            int v=(R+row)%W;
            row=(row+1)%W;
            int z=oz+v-R;
            for(int u=0;u<W;){
                int first=ox+u-R,end=Math.min(W,u+16-(first&15));
                var chunk=level.getChunkSource().getChunkNow(first>>4,z>>4);
                for(;u<end;u++){
                    int i=v*W+u,wx=ox+u-R;
                    int alt=chunk==null?EMPTY:chunk.getHeight(Heightmap.Types.WORLD_SURFACE,wx,z);
                    if(alt<level.getMinBuildHeight())alt=EMPTY;
                    if(heights[i]!=alt){
                        heights[i]=alt;dirty=true;colors[i]=0;
                        if(i+1<colors.length)colors[i+1]=0;
                        if(i+W<colors.length)colors[i+W]=0;
                    }
                }
            }
        }
    }
    double scale(){return Math.min(w,h)*viewZoom/(R*2.15);}
    double angle(){return viewYaw;}
    double tilt(){return 1+blend*(Math.sin(viewPitch)-1);}
    double rise(){return blend*Math.cos(viewPitch)*.76;}
    int sx(double u,double v){return (int)Math.round(projectX(u,v));}
    int sy(double u,double v,double altitude){return (int)Math.round(projectY(u,v,altitude));}
    double projectX(double u,double v){
        return x+w*.5+scale()*((u-viewX)*Math.cos(viewYaw)-(v-viewZ)*Math.sin(viewYaw));
    }
    double projectY(double u,double v,double altitude){
        return y+h*.5+scale()*(((u-viewX)*Math.sin(viewYaw)+(v-viewZ)*Math.cos(viewYaw))*tilt()-altitude*rise());
    }
    void move(double dx,double dy){
        double k=Math.min(w,h)*zoom/(R*2.15);
        double a=angle(),u=dx/k,v=dy/(k*tilt());
        cx=Math.clamp(cx-u*Math.cos(a)-v*Math.sin(a),-R,R);
        cz=Math.clamp(cz+u*Math.sin(a)-v*Math.cos(a),-R,R);
        dirty=true;
    }
    void magnify(double factor,double px,double py){
        double old=zoom;
        zoom=Math.clamp(zoom*factor,.65,6);
        move((px-x-w*.5)*(1-zoom/old),(py-y-h*.5)*(1-zoom/old));
    }
    boolean inside(double u,double v){return u>=x&&v>=y&&u<x+w&&v<y+h;}
    BlockPos pick(double u,double v){
        if(!inside(u,v))return null;
        int i=hit[(int)((v-y)*th/h)*tw+(int)((u-x)*tw/w)];
        return i<0||heights[i]==EMPTY?null:new BlockPos(ox+i%W-R,heights[i],oz+i/W-R);
    }
    // Height and slope alone determine colour, including exposed cliff faces.
    private int shade(double intensity){
        double k=Math.clamp(intensity,0,1);
        int r=(int)(11+((accent>>16&255)-11)*k);
        int g=(int)(25+((accent>>8&255)-25)*k);
        int b=(int)(38+((accent&255)-38)*k);
        return 0xff000000|b<<16|g<<8|r;
    }
    private int surface(int i,int alt){
        int north=i>=W?heights[i-W]:EMPTY,west=i%W!=0?heights[i-1]:EMPTY;
        int dz=north==EMPTY?0:alt-north,dx=west==EMPTY?0:alt-west;
        double tone=.31+.23*Math.tanh((alt-oy)/28.0)+.047*Math.clamp(dx+dz,-3,3);
        if((dx!=0||dz!=0)&&Math.floorMod(alt,8)==0)tone+=.085;
        return shade(tone);
    }
    private void rebuild(){
        var pixels=image.getPixels();
        Arrays.fill(hit,-1);
        pixels.fillRect(0,0,tw,th,0xff21150b);
        double a=angle(),cos=Math.cos(a),sin=Math.sin(a),k=scale(),t=tilt();
        double ys=k*th/h,step=1/(ys*t),lift=rise()*ys;
        double cx=viewX,cz=viewZ;
        boolean angled=blend>0||Math.abs(sin)>.00001||cos<0;
        int margin=angled?(int)Math.ceil(R*1.42/step):th/2+1;
        int offset=angled?(int)Math.round(-(cx*sin+cz*cos)/step):0;
        // Walk from the far edge of the map towards the viewer. Vertical spans
        // close the visible sides of raised blocks. The last visible cell wins.
        int min=offset-margin,max=offset+margin;
        if(angled){
            int low=oy,high=oy;
            for(int alt:heights)if(alt!=EMPTY){
                low=Math.min(low,alt);high=Math.max(high,alt);
            }
            min=Math.max(min,(int)Math.round((low-oy)*lift)-th/2-2);
            max=Math.min(max,(int)Math.round((high-oy)*lift)+th/2+2);
        }
        int side=shade(.19),middle=shade(.135),deep=shade(.095),base=shade(.055);
        double du=step*sin,dv=step*cos;
        for(int col=0;col<tw;col++){
            double across=(col+.5-tw*.5)*w/tw/k;
            double baseU=cx+across*cos+.5+R+.5*du,baseV=cz-across*sin+.5+R+.5*dv;
            int prev=EMPTY,prevY=0,last=-1,paint=0;
            for(int j=min;j<=max;j++){
                double u=baseU+j*du,v=baseV+j*dv;
                if(u<0||v<0||u>=W||v>=W){prev=EMPTY;continue;}
                int i=(int)v*W+(int)u,alt=heights[i];
                if(alt==EMPTY){prev=EMPTY;continue;}
                int py=th/2+j-(int)Math.round((alt-oy)*lift);
                if(prev!=EMPTY&&py>prevY+1){
                    for(int b=Math.max(0,prevY+1);b<Math.min(th,py);b++){
                        int rock=b-prevY;
                        pixels.setPixelRGBA(col,b,rock<5?side:rock<11?middle:rock<19?deep:base);
                        hit[b*tw+col]=last;
                    }
                }
                if(py>=0&&py<th){
                    if(last!=i){
                        if(colors[i]==0)colors[i]=surface(i,alt);
                        paint=colors[i];
                    }
                    pixels.setPixelRGBA(col,py,paint);hit[py*tw+col]=i;
                }
                prev=alt;prevY=py;last=i;
            }
        }
        image.upload();image.setFilter(true,false);dirty=false;
    }
    void draw(GuiGraphics g){
        animate();
        if(dirty)rebuild();
        g.blit(id,x,y,w,h,0,0,tw,th,tw,th);
    }
}
