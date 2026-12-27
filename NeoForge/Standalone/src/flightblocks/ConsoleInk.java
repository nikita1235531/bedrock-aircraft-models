package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Shared, client-only console drawing. Coordinates are in GUI units. */
final class ConsoleInk {
    private static final int SIZE=48, ATLAS=SIZE*16;
    private static final int[] advance=new int[256];
    private static ResourceLocation glyphs;
    private static boolean fallback;
    private static final String CHARS;
    static {
        StringBuilder chars=new StringBuilder();
        for(char c=32;c<127;c++)chars.append(c);
        for(char c=0x410;c<=0x44f;c++)chars.append(c);
        CHARS=chars+"Ёё№°·—–…×←→↑↓±−";
    }
    private static void prepare(){
        if(glyphs!=null||fallback)return;
        // Rasterise once, in memory. Never package or load external font files.
        var sheet=new BufferedImage(ATLAS,ATLAS,BufferedImage.TYPE_INT_ARGB);
        try{
            var brush=sheet.createGraphics();
            try{
                brush.setFont(new java.awt.Font("SansSerif",java.awt.Font.BOLD,36));
                brush.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                brush.setColor(java.awt.Color.WHITE);
                for(int i=0;i<CHARS.length();i++){
                    char c=CHARS.charAt(i);
                    advance[i]=brush.getFontMetrics().charWidth(c);
                    brush.drawString(String.valueOf(c),i%16*SIZE+4,i/16*SIZE+35);
                }
            }finally{brush.dispose();}
        }catch(RuntimeException|LinkageError|java.awt.AWTError e){fallback=true;return;}
        var atlas=new DynamicTexture(ATLAS,ATLAS,false);
        var pixels=atlas.getPixels();
        // Prefilter coverage so small letters stay legible even with nearest sampling.
        int[] data=((java.awt.image.DataBufferInt)sheet.getRaster().getDataBuffer()).getData();
        for(int y=1;y<ATLAS-1;y++)for(int x=1;x<ATLAS-1;x++){
            int i=y*ATLAS+x;
            int alpha=((data[i]>>>24)*4+(data[i-1]>>>24)+(data[i+1]>>>24)
                    +(data[i-ATLAS]>>>24)+(data[i+ATLAS]>>>24))/8;
            pixels.setPixelRGBA(x,y,(alpha<<24)|0xffffff);
        }
        atlas.upload();
        atlas.setFilter(true,false);
        glyphs=Minecraft.getInstance().getTextureManager().register("flightblocks_console",atlas);
    }
    private static int measure(String s){
        prepare();
        if(fallback)return -1;
        int n=0;
        for(int i=0;i<s.length();i++){
            int k=CHARS.indexOf(s.charAt(i));
            if(k<0)return -1;
            n+=advance[k];
        }
        return n;
    }
    static int width(Component s){return width(s.getString());}
    static int width(String s){
        int n=measure(s);
        return n<0?Minecraft.getInstance().font.width(s):(n+3)/4;
    }
    static String fit(String s,int max){
        if(width(s)<=max)return s;
        int end=s.length();
        while(end>0&&width(s.substring(0,end)+"…")>max)end--;
        return s.substring(0,end)+"…";
    }
    static void text(GuiGraphics g,Component s,int x,int y,int c){text(g,s.getString(),x,y,c);}
    static void center(GuiGraphics g,String s,int x,int y,int c){text(g,s,x-width(s)/2,y,c);}
    static void text(GuiGraphics g,String s,int x,int y,int color){
        if(measure(s)<0){g.drawString(Minecraft.getInstance().font,s,x,y,color,false);return;}
        draw(g,s,x,y,color);
    }
    private static void draw(GuiGraphics g,String s,float x,float y,int color){
        var pen=g.bufferSource().getBuffer(RenderType.text(glyphs));
        var m=g.pose().last().pose();
        float l=x-1,t=y-1;
        for(int i=0;i<s.length();i++){
            int k=CHARS.indexOf(s.charAt(i));
            float u=(k%16)/16f,v=(k/16)/16f,d=1/16f;
            if(k!=0){
                pen.addVertex(m,l,t,0).setColor(color).setUv(u,v).setLight(0xf000f0);
                pen.addVertex(m,l,t+12,0).setColor(color).setUv(u,v+d).setLight(0xf000f0);
                pen.addVertex(m,l+12,t+12,0).setColor(color).setUv(u+d,v+d).setLight(0xf000f0);
                pen.addVertex(m,l+12,t,0).setColor(color).setUv(u+d,v).setLight(0xf000f0);
            }
            l+=advance[k]*.25f;
        }
    }
    static void button(GuiGraphics g,Component message,int x,int y,int w,boolean selected,int color){
        String s=fit(message.getString(),w-4);
        int start=x+(w-width(s))/2;
        if(selected&&measure(s)>=0){
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)if(i!=0||j!=0)
                draw(g,s,start+i*.6f,y+5+j*.6f,0x960a1a24);
        }
        text(g,s,start,y+5,selected?0xffffffff:color);
    }
    static void line(GuiGraphics g,double x,double y,double a,double b,double width,int color){
        double dx=a-x,dy=b-y,len=Math.sqrt(dx*dx+dy*dy);
        if(len<.001)return;
        double nx=-dy/len,ny=dx/len;
        double feather=.62/Minecraft.getInstance().getWindow().getGuiScale();
        double inner=Math.max(0,width*.5-feather),outer=width*.5+feather;
        var pen=g.bufferSource().getBuffer(RenderType.gui());
        var m=g.pose().last().pose();
        for(int i=0;i<3;i++){
            double lo=i==0?-outer:i==1?-inner:inner,hi=i==0?-inner:i==1?inner:outer;
            int c=i==0?color&0xffffff:color,d=i==2?color&0xffffff:color;
            pen.addVertex(m,(float)(x+nx*lo),(float)(y+ny*lo),0).setColor(c);
            pen.addVertex(m,(float)(x+nx*hi),(float)(y+ny*hi),0).setColor(d);
            pen.addVertex(m,(float)(a+nx*hi),(float)(b+ny*hi),0).setColor(d);
            pen.addVertex(m,(float)(a+nx*lo),(float)(b+ny*lo),0).setColor(c);
        }
    }
    static void ring(GuiGraphics g,double x,double y,double r,double h,int color){
        int steps=Math.clamp((int)(10*Math.sqrt(r)),48,256);
        double a=x+r,b=y;
        for(int i=1;i<=steps;i++){
            double angle=i*2*Math.PI/steps,u=x+r*Math.cos(angle),v=y+h*Math.sin(angle);
            line(g,a,b,u,v,1.15,color);
            a=u;b=v;
        }
    }
}
