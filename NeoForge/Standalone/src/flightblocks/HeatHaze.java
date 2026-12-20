package flightblocks;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import java.util.ArrayList;

/** A single colour snapshot for all visible exhausts. Keep the world's depth buffer. */
@EventBusSubscriber(modid="flightblocks", value=Dist.CLIENT)
public final class HeatHaze {
    private static final ArrayList<Wake> wakes = new ArrayList<>();
    private static TextureTarget snapshot;
    private static boolean collecting;
    // Roxy loads the Voxy renderer under its own mod id. Avoid copying or rebinding
    // the scene framebuffer while it is compositing LOD terrain. Mesh effects stay on.
    private static final class Lod {
        static final boolean active=net.neoforged.fml.ModList.get().isLoaded("roxy")
            ||net.neoforged.fml.ModList.get().isLoaded("voxy");
    }
    private static final int ROWS = 24, COLS = 10;
    private record Wake(Vector4f start, Vector4f end, float radius, float power, float time, boolean plume) {}

    static void add(PoseStack pose, float x, float y, float z, float length, float radius,
                    float power, float time) {
        collect(pose,x,y,z,length,radius,power,time,false);
    }

    static void addPlume(PoseStack pose, float x, float y, float z, float length, float radius,
                         float power, float time) {
        collect(pose,x,y,z,length,radius,power,time,true);
    }

    private static void collect(PoseStack pose, float x, float y, float z, float length, float radius,
                                float power, float time, boolean plume) {
        if (!collecting || power <= .015f || wakes.size() >= 32) return;
        Matrix4f m = new Matrix4f(RenderSystem.getProjectionMatrix())
            .mul(RenderSystem.getModelViewMatrix()).mul(pose.last().pose());
        Vector4f a = m.transform(new Vector4f(x,y,z,1));
        Vector4f b = m.transform(new Vector4f(x,y,z+length,1));
        if (a.w < .15f || b.w < .15f || a.w > 140) return;
        float halfWidth = radius * Math.abs(RenderSystem.getProjectionMatrix().m11()) / a.w;
        a.div(a.w);
        b.div(b.w);
        if (Math.min(a.x,b.x)>1.3f || Math.max(a.x,b.x)<-1.3f ||
            Math.min(a.y,b.y)>1.3f || Math.max(a.y,b.y)<-1.3f) return;
        if (halfWidth * Minecraft.getInstance().getMainRenderTarget().height < 3) return;
        wakes.add(new Wake(a,b,halfWidth,Math.min(power,1),time,plume));
    }

    @SubscribeEvent public static void stage(RenderLevelStageEvent event) {
        if (Lod.active)return;
        if (event.getStage()==RenderLevelStageEvent.Stage.AFTER_SKY ||
            event.getStage()==RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            wakes.clear();
            collecting = true;
        }
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        collecting = false;
        if (wakes.isEmpty()) return;
        var target = Minecraft.getInstance().getMainRenderTarget();
        int w=target.width, h=target.height;
        // Don't read unrelated buffers in alternate shader passes.
        if (w<=0 || h<=0 || GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)!=target.frameBufferId) return;
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int texture = RenderSystem.getShaderTexture(0);
        var shader = RenderSystem.getShader();
        float[] colour = RenderSystem.getShaderColor().clone();
        var projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        var view = RenderSystem.getModelViewStack();
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean writing = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        view.pushMatrix();
        try {
            if (snapshot==null || snapshot.width!=w || snapshot.height!=h) {
                if (snapshot!=null) snapshot.destroyBuffers();
                snapshot=new TextureTarget(w,h,false,Minecraft.ON_OSX);
                snapshot.setFilterMode(GL11.GL_LINEAR);
                target.bindWrite(false);
            }
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,target.frameBufferId);
            snapshot.bindRead();
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D,0,0,0,0,0,w,h);
            snapshot.unbindRead();
            view.identity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(new Matrix4f(),sorting);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0,snapshot.getColorTextureId());
            var mesh=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            for (Wake wake:wakes) draw(mesh,wake,w,h);
            BufferUploader.drawWithShader(mesh.buildOrThrow());
        } finally {
            wakes.clear();
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection,sorting);
            RenderSystem.setShaderTexture(0,texture);
            RenderSystem.setShader(()->shader);
            RenderSystem.setShaderColor(colour[0],colour[1],colour[2],colour[3]);
            RenderSystem.depthMask(writing);
            if (!depth) RenderSystem.disableDepthTest();
            if (blend) RenderSystem.enableBlend();
            if (cull) RenderSystem.enableCull();
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,previousRead);
        }
    }

    private static void draw(BufferBuilder mesh, Wake wake, int width, int height) {
        var a=wake.start; var b=wake.end;
        float aspect=(float)width/height;
        float dx=(b.x-a.x)*aspect, dy=b.y-a.y;
        float len=(float)Math.hypot(dx,dy);
        float nx=len<.0001f?1:-dy/len, ny=len<.0001f?0:dx/len;
        // Round end caps keep the effect visible in a rear view.
        float r=wake.radius;
        int rows=wake.plume ? 48 : ROWS;
        for(int i=0;i<rows;i++) for(int j=0;j<COLS;j++) for(int corner=0;corner<4;corner++){
            float u=(i+((corner==1||corner==2)?1:0))/(float)rows;
            float v=2*(j+(corner>=2?1:0))/(float)COLS-1;
            float cross=v*r*(wake.plume ? .56f+1.12f*u : .78f+u*.68f);
            float cap=r*(2*u-1)*(wake.plume ? Math.max(0,1-len/r) : 1);
            float x=a.x+(dx*u+nx*cross+ny*cap)/aspect;
            float y=a.y+dy*u+ny*cross-nx*cap;
            float z=a.z+(b.z-a.z)*u;
            float sx,sy;
            if (wake.plume) {
                float scale = HazeWave.fade(u,v) * wake.power * Math.min(8f, r * height * .14f);
                float drift = .11f * wake.power * HazeWave.wave(u, v, wake.time);
                v += drift;
                sx=scale*HazeWave.ripple(u,v,wake.time,0);
                sy=scale*HazeWave.ripple(u,v,wake.time,73);
            } else {
                float scale=HazeWave.envelope(u,v)*wake.power*Math.min(4f,r*height*.11f);
                sx=scale*HazeWave.wave(u,v,wake.time);
                sy=scale*HazeWave.wave(u,-v,wake.time+3.1f);
            }
            mesh.addVertex(x,y,z).setUv(.5f+x*.5f+sx/width,.5f+y*.5f+sy/height)
                .setColor(255,255,255,255);
        }
    }
}
