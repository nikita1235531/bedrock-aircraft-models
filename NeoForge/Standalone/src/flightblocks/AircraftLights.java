package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Client-only additive lighting. No temporary blocks or light-engine updates. */
final class AircraftLights {
    private static final float[] RADIUS = {0, .13f, .22f, .255f, .285f, .32f, .37f, .48f, .64f};
    private static final float[] DEPTH = {0, 0, .01f, .045f, .08f, .082f, .065f, .05f, .05f};
    private static final float[] GLOW = {.62f, .52f, .19f, .32f, .92f, .49f, .15f, .045f, 0};
    private static final int SEGMENTS=32;
    private static final float[] COS=new float[SEGMENTS], SIN=new float[SEGMENTS];
    static {
        for(int i=0;i<SEGMENTS;i++){
            double angle=2*Math.PI*i/SEGMENTS;
            COS[i]=(float)Math.cos(angle);
            SIN[i]=(float)Math.sin(angle);
        }
    }

    static void beacon(Jet p,PoseStack stack,MultiBufferSource buffers,float pulse) {
        if(pulse<.01f)return;
        // Fixed spine ahead of the movable air brake, in Bedrock pixels.
        float y=p.variant==FlightBlocks.F22?57f:p.variant==FlightBlocks.F16C?49f:p.variant==FlightBlocks.RAFALE?58f:(p.variant==2||p.variant==3)?58.6f:p.variant<2?56.25f:63.1f;
        var pose=stack.last().pose();
        var center=pose.transformPosition(0,y/16,-18f/16,new org.joml.Vector3f());
        var out=buffers.getBuffer(RenderType.lightning());
        float radius=.28f*pose.getScale(new org.joml.Vector3f()).x;
        for(int i=0;i<12;i++){
            double a=i*Math.PI/6,b=(i+1)*Math.PI/6;
            for(int j=0;j<4;j++) {
                double angle=j<2?a:b;
                boolean core=j==0 || j==3;
                float r=core?0:radius;
                out.addVertex(center.x+r*(float)Math.cos(angle),center.y+r*(float)Math.sin(angle),center.z)
                    .setColor(255,32,12,core?(int)(255*pulse):0);
            }
        }
    }

    static void slit(PoseStack stack,VertexConsumer out,float x,float y,float z,float heat,float flame,float rear){
        float power=Math.min(1,.52f*heat+.65f*flame)*EngineLights.ease(rear*1.6f);
        if(power<=.01f)return;
        // Feather the glow inside the exhaust, retaining a dark metal border.
        for(int i=0;i<SEGMENTS;i++){
            for(int k=0;k<4;k++){
                int a=(i+(k>=2?1:0))%SEGMENTS;
                boolean core=k==0||k==3;
                float u=COS[a],v=SIN[a];
                float w=core?.38f:.685f,h=core?.028f:.274f;
                out.addVertex(stack.last(),x+w*u,y+h*v,z-.293f)
                    .setColor(255,core?192:83,core?113:39,core?(int)(230*power):0);
            }
            out.addVertex(stack.last(),x,y,z-.293f).setColor(255,208,142,(int)(243*power));
            for(int k=0;k<3;k++){
                int a=(i+Math.min(k,1))%SEGMENTS;
                out.addVertex(stack.last(),x+.38f*COS[a],y+.028f*SIN[a],z-.293f)
                    .setColor(255,192,113,(int)(230*power));
            }
        }
    }

    static float radiance(float ignition,float throttle,float flame) {
        float hot=ignition*(1.15f+.9f*EngineLights.ease(throttle));
        return Math.clamp(hot+(1-hot)*flame,0f,1f);
    }

    static void nozzle(PoseStack stack, MultiBufferSource buffers, float x, float y, float z,
                       float heat, float flame, float aperture, float rearView, float time, int detail) {
        float visible = EngineLights.ease(rearView * 2.8f);
        if (heat * visible <= .005f) return;
        var out = buffers.getBuffer(RenderType.lightning());
        var pose = stack.last().pose();
        float intensity = visible * heat * (.67f + .33f * heat);
        int step = 1 << detail;
        boolean showSeams = detail < 2;
        for (int band = 0; band < RADIUS.length - 1; band++) {
            for (int sector = 0; sector < SEGMENTS; sector += step) {
                int next = (sector + step) % SEGMENTS;
                rim(out, pose, x, y, z, sector, band, aperture, heat, flame, intensity, time, showSeams);
                rim(out, pose, x, y, z, sector, band + 1, aperture, heat, flame, intensity, time, showSeams);
                rim(out, pose, x, y, z, next, band + 1, aperture, heat, flame, intensity, time, showSeams);
                rim(out, pose, x, y, z, next, band, aperture, heat, flame, intensity, time, showSeams);
            }
        }
    }

    private static void rim(VertexConsumer out, Matrix4f pose, float x, float y, float z,
                            int sector, int band, float aperture, float heat, float flame,
                            float intensity, float time, boolean showSeams) {
        float radius = RADIUS[band] * aperture;
        boolean lip = band >= 3 && band <= 6;
        float seams = showSeams && lip && sector % 4 == 0 ? .55f : 1f;
        float flicker = .95f + .05f * (float) Math.sin(time * 1.77 + sector * .6);
        float whiteHot = EngineLights.ease((heat - .45f) / .55f);
        int green = Math.round(32 + 108 * heat + (lip ? 63 : 104) * whiteHot);
        int blue = Math.round(7 + 37 * whiteHot + (lip ? 12 : 123) * flame);
        int alpha = Math.round(255 * GLOW[band] * intensity * seams * flicker);
        out.addVertex(pose, x + COS[sector] * radius, y + SIN[sector] * radius, z + DEPTH[band])
                .setColor(255, green, blue, alpha);
    }

}
