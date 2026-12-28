package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Solid part of the exhaust, drawn in the space of the missile model. The jet leaves along +Z. */
final class MotorPlume {
    static void ribbon(VertexConsumer out,Matrix4f m,Vec3 a,Vec3 b,Vec3 left,Vec3 right,int color){
        vertex(out,m,a.add(left),color);
        vertex(out,m,b.add(right),color);
        vertex(out,m,b.subtract(right),color);
        vertex(out,m,a.subtract(left),color);
    }
    private static void vertex(VertexConsumer out,Matrix4f m,Vec3 p,int color){
        out.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(color);
    }

    /** Side nozzles of the Kh-25 and the engine gondola of the Kh-59M, in model blocks. */
    static final float TWIN_X=.16f,TWIN_Z=-.30f,GONDOLA_Y=-.31f,GONDOLA_Z=-1.18f;

    static void draw(Weapon w,float t,int burn,PoseStack stack,MultiBufferSource buffers){
        var s=MotorStyle.of(w);
        if(s==null||t<=0)return;
        var p=s.plume;
        float flame=MissileVisual.pause(w,t)?0:s.flame(t,burn),cruise=s.cruise(t,burn);
        if(flame<=.01f&&cruise<=.01f)return;
        var level=Minecraft.getInstance().level;
        float night=level==null?0:(float)Tracer.nightFactor(level.getTimeOfDay(0));
        float flicker=1+p.pulse*(float)(Math.sin(t*p.rate)*.7+Math.sin(t*p.rate*2.31+1)*.3);
        var out=buffers.getBuffer(RenderType.debugQuads());
        stack.pushPose();
        stack.translate(0,MissileVisual.height(w),MissileVisual.nozzle(w)+.006f);
        flash(out,stack.last().pose(),s,t);
        if(flame>0){
            if(p.jet==MotorStyle.J.TWIN)for(int side=-1;side<=1;side+=2){
                stack.pushPose();
                stack.translate(side*TWIN_X,0,TWIN_Z);
                stack.mulPose(Axis.YP.rotationDegrees(side*15));
                jet(out,stack.last().pose(),p,flame,flicker,night);
                stack.popPose();
            }else{
                stack.pushPose();
                if(p.vector>0){
                    // Vectored thrust turns the missile right after it leaves the rail.
                    float swing=p.vector*Math.max(.18f,1-t/26);
                    stack.mulPose(Axis.YP.rotationDegrees(swing*(float)Math.sin(t*1.7)));
                    stack.mulPose(Axis.XP.rotationDegrees(swing*(float)Math.sin(t*1.15+1)));
                }
                jet(out,stack.last().pose(),p,flame,flicker,night);
                stack.popPose();
            }
        }
        if(cruise>0){
            switch(p.jet){
                case RAM -> ram(out,stack.last().pose(),p,cruise,flicker,night);
                case BOOSTED -> {
                    stack.translate(0,GONDOLA_Y,GONDOLA_Z);
                    haze(out,stack.last().pose(),p,p.cruiseCore,p.cruiseBody,p.radius*p.steady,cruise,t);
                }
                default -> haze(out,stack.last().pose(),p,p.core,p.body,p.radius,cruise,t);
            }
        }
        stack.popPose();
    }

    private static void flash(VertexConsumer out,Matrix4f m,MotorStyle s,float t){
        float flash=MissileVisual.flash(5*t/s.flash.duration());
        var kind=s.flash.kind();
        if(kind==MotorStyle.F.DOUBLE)flash=Math.max(flash,.78f*MissileVisual.flash(5*t/s.flash.duration()-3));
        if(flash<=0)return;
        float width=s.flash.size()*flash,r=s.plume.radius;
        float depth=switch(kind){
            case DISC -> .15f;
            case PIN -> .95f;
            case BLOOM -> .56f;
            default -> .35f;
        };
        boolean soft=kind==MotorStyle.F.SOFT,star=kind==MotorStyle.F.STAR;
        int alpha=Math.round((soft?45:175)*flash);
        band(out,m,0,r,depth*.4f,width,s.plume.body,alpha,alpha/2,star);
        band(out,m,depth*.4f,width,depth,0,s.plume.body,alpha/2,0,star);
    }

    private static void jet(VertexConsumer out,Matrix4f m,MotorStyle.Plume p,float power,float flicker,float night){
        float r=p.radius*(.55f+.45f*power),len=p.length*power*flicker;
        float waist=switch(p.jet){
            case NEEDLE -> .48f;
            case BELL -> 1.75f;
            case TWIN -> 1.1f;
            default -> .95f;
        };
        band(out,m,0,r*(2.1f+night),len*1.22f,0,p.edge,Math.round((46+night*52)*power),0,false);
        if(p.cells>1){
            diamonds(out,m,r,len,p.cells,p.core,p.body,power,false);
            return;
        }
        float mid=len*(p.jet==MotorStyle.J.BELL?.42f:.32f);
        int a=Math.round(218*Math.min(1,power*1.15f));
        band(out,m,0,r,mid,r*waist,p.body,a,a*2/3,false);
        band(out,m,mid,r*waist,len,0,p.body,a*2/3,0,false);
        band(out,m,0,r*.72f,len*(p.jet==MotorStyle.J.NEEDLE?.80f:.62f),0,p.core,Math.min(255,a+a/4),0,false);
    }
    /** Standing shock pattern of a narrow supersonic jet. */
    private static void diamonds(VertexConsumer out,Matrix4f m,float r,float len,int cells,int core,int body,float power,boolean clear){
        for(int i=0;i<cells;i++){
            float z=len*i/cells,end=len*(i+1)/cells,mid=z+(end-z)*.40f;
            float shrink=1-i*.62f/cells;
            int a=Math.round((clear?120:205)*power*(1-i*.7f/cells));
            band(out,m,z,r*(i==0?.95f:.22f)*shrink,mid,r*.92f*shrink,body,a,a,false);
            band(out,m,mid,r*.92f*shrink,end,r*.20f*shrink,body,a,a*3/4,false);
            band(out,m,z,r*.12f,mid,r*.52f*shrink,core,Math.min(255,a+40),Math.min(255,a+40),false);
            band(out,m,mid,r*.52f*shrink,end,r*.08f,core,Math.min(255,a+40),a/2,false);
        }
    }
    private static void ram(VertexConsumer out,Matrix4f m,MotorStyle.Plume p,float power,float flicker,float night){
        float r=p.radius*p.steady*1.05f,len=p.length*.62f*p.steady*flicker;
        band(out,m,0,r*(1.7f+night*.8f),len*1.1f,0,p.cruiseBody,Math.round((26+44*night)*power),0,false);
        diamonds(out,m,r,len,4,p.cruiseCore,p.cruiseBody,power,true);
    }
    /** Alternating translucent ripples. No framebuffer sampling. */
    private static void haze(VertexConsumer out,Matrix4f m,MotorStyle.Plume p,int hot,int dark,float r,float power,float t){
        float len=p.length;
        for(int i=0;i<5;i++){
            float f=(i+(t*p.rate*.085f)%1)/5,z=len*f;
            band(out,m,z,r*(1+f),z+.23f,r*(1.6f+f*1.1f),i%2==0?hot:dark,Math.round(46*(1-f)*power),0,false);
        }
        band(out,m,0,r*.7f,len*.22f,0,hot,Math.round(58*power),0,false);
    }
    private static final float[] RING={1,.7071f,0,-.7071f,-1,-.7071f,0,.7071f};
    private static void band(VertexConsumer out,Matrix4f m,float z,float r,float end,float tip,int rgb,int a,int b,boolean star){
        for(int i=0;i<8;i++){
            float k=star&&i%2==0?1.8f:1;
            float h=star&&i%2==1?1.8f:1;
            float x=k*RING[i],y=k*RING[(i+6)%8];
            float u=h*RING[(i+1)%8],v=h*RING[(i+7)%8];
            out.addVertex(m,x*r,y*r,z).setColor((a<<24)|rgb);
            out.addVertex(m,u*r,v*r,z).setColor((a<<24)|rgb);
            out.addVertex(m,u*tip,v*tip,end).setColor((b<<24)|rgb);
            out.addVertex(m,x*tip,y*tip,end).setColor((b<<24)|rgb);
        }
    }
}
