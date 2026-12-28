package flightblocks;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import static flightblocks.Deck.font;

/** Thin strokes in the GUI batch. No world shader or persistent render state. */
final class HudInk {
    final GuiGraphics g;
    private static final int SHADE=0x8a08090a;
    HudInk(GuiGraphics g){this.g=g;}
    void line(float x,float y,float a,float b,float w,int color){
        float dx=a-x,dy=b-y;
        double len=Math.hypot(dx,dy);
        if(len<.001)return;
        float u=(float)(-dy*w*.5/len),v=(float)(dx*w*.5/len);
        var pen=g.bufferSource().getBuffer(RenderType.gui());
        var m=g.pose().last().pose();
        pen.addVertex(m,x+u,y+v,0).setColor(color);
        pen.addVertex(m,a+u,b+v,0).setColor(color);
        pen.addVertex(m,a-u,b-v,0).setColor(color);
        pen.addVertex(m,x-u,y-v,0).setColor(color);
    }
    void stroke(float x,float y,float a,float b,int color){
        line(x,y,a,b,2.1f,SHADE);
        line(x,y,a,b,1.05f,color);
    }
    void box(float x,float y,float w,float h,int color){
        stroke(x,y,x+w,y,color);stroke(x+w,y,x+w,y+h,color);
        stroke(x+w,y+h,x,y+h,color);stroke(x,y+h,x,y,color);
    }
    void diamond(float x,float y,float r,int color){
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2)stroke(x+i*r,y,x,y+j*r,color);
    }
    private static final float[] SIN=new float[129];
    static {for(int i=0;i<SIN.length;i++)SIN[i]=(float)Math.sin(i*Math.PI/48);}
    private static void point(VertexConsumer pen,Matrix4f m,float x,float y,float r,int i,int color){
        pen.addVertex(m,x+SIN[i+24]*r,y+SIN[i]*r,0).setColor(color);
    }
    void ring(float x,float y,float r,int color){
        int step=r<8?4:r<20?2:1;
        var pen=g.bufferSource().getBuffer(RenderType.gui());
        var m=g.pose().last().pose();
        for(int pass=0;pass<2;pass++){
            float w=pass==0?1.12f:.52f;
            int c=pass==0?SHADE:color;
            for(int i=0;i<96;i+=step){
                point(pen,m,x,y,r-w,i,c);point(pen,m,x,y,r-w,i+step,c);
                point(pen,m,x,y,r+w,i+step,c);point(pen,m,x,y,r+w,i,c);
            }
        }
    }
    /** Whole screen pixels per font pixel keep the lettering sharp. Small windows keep the design size instead. */
    static float snap(float scale,float pixels){
        float size=scale*pixels;
        return size<1.45f?scale:(float)Math.ceil(size-.45f)/pixels;
    }
    void label(String s,float x,float y,float scale,int color){
        var pose=g.pose();
        float pixels=pose.last().pose().m00()*(float)net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
        float size=snap(scale,pixels);
        float left=x-font().width(s)*size*.5f,top=y+4*(scale-size);
        pose.pushPose();
        pose.translate(Math.round(left*pixels)/pixels,Math.round(top*pixels)/pixels,0);
        pose.scale(size,size,1);
        g.drawString(font(),s,0,0,color,true);
        pose.popPose();
    }
}
