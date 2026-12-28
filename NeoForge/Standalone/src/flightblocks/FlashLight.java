package flightblocks;

import java.io.IOException;
import java.util.*;
import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL30;

/**
 * Light of motors and warheads on terrain and aircraft. Drawn over the finished picture,
 * so it needs no block updates and leaves no light behind.
 */
final class FlashLight {
    private static final int LIMIT=8;
    private record Flash(Vec3 at,float radius,float power,int rgb,double born,float life){}
    private record Light(Vec3 at,float radius,float power,int rgb){}
    private static final ArrayDeque<Flash> flashes=new ArrayDeque<>();
    private static ShaderInstance shader;
    private static TextureTarget copy;
    private static boolean failed;

    @EventBusSubscriber(modid="flightblocks",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
    static final class Loader {
        @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),FlightBlocks.id("flash"),DefaultVertexFormat.POSITION),
                loaded->{shader=loaded;failed=false;});
        }
    }

    static void clear(){flashes.clear();}
    static void add(Vec3 at,float radius,float power,int rgb,double now,float life){
        if(flashes.size()>=12)flashes.removeFirst();
        flashes.addLast(new Flash(at,radius,power,rgb,now,life));
    }

    /** A shader pack brings its own lighting and its own render targets. */
    private static boolean foreign(){
        if(!ModList.get().isLoaded("iris")&&!ModList.get().isLoaded("oculus"))return false;
        try{
            var api=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return (boolean)api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
        }catch(ReflectiveOperationException|LinkageError ex){return true;}
    }

    static void render(RenderLevelStageEvent event,float day){
        var mc=Minecraft.getInstance();
        if(shader==null||failed||mc.level==null||foreign())return;
        float t=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now=mc.level.getGameTime()+t;
        flashes.removeIf(f->now-f.born>=f.life);
        Vec3 eye=event.getCamera().getPosition();
        var lights=new ArrayList<Light>();
        // Daylight outshines a flash. At night it reaches far.
        float strength=1.15f-.92f*day;
        for(var f:flashes){
            float age=(float)Math.max(0,(now-f.born)/f.life);
            float power=f.power*strength*(1-age)*(1-age)*(.92f+.08f*(float)Math.sin(now*5.1));
            if(power>.02f&&f.at.distanceTo(eye)<f.radius+360)lights.add(new Light(f.at,f.radius,power,f.rgb));
        }
        if(strength>.4f)for(var e:mc.level.entitiesForRendering()){
            if(!(e instanceof Missile m)||m.lit()<0||MotorStyle.of(m.weapon).turbojet())continue;
            var style=MotorStyle.of(m.weapon);
            float flame=MissileVisual.pause(m.weapon,m.lit()+t)?0:style.flame(m.lit()+t,m.burn()),power=Math.max(flame,style.plume.jet==MotorStyle.J.RAM?.5f*style.cruise(m.lit()+t,m.burn()):0);
            if(power<=.05f)continue;
            int tint=flame>.2f?style.plume.body:style.plume.cruiseBody;
            Vec3 at=m.getPosition(t).subtract(m.getLookAngle().scale(MissileVisual.nozzle(m.weapon)+.4));
            if(at.distanceToSqr(eye)<260*260)
                lights.add(new Light(at,20+90*style.plume.radius,(1.1f+3.2f*style.plume.radius)*power*strength*(.86f+.14f*(float)Math.sin(now*4.3+m.getId())),tint));
        }
        if(strength>.35f)FlareDisplay.lights(now,(at,power)->{if(at.distanceTo(eye)<320)lights.add(new Light(at,34,1.7f*power*strength,0xffe2ae));});
        if(lights.isEmpty())return;
        lights.sort(Comparator.comparingDouble(l->l.at.distanceToSqr(eye)/(l.radius*l.radius*l.power)));
        try{draw(event,lights.subList(0,Math.min(LIMIT,lights.size())),eye,mc.getMainRenderTarget());}
        catch(RuntimeException ex){
            failed=true; // Light is optional. Never let it stop the frame.
            System.getLogger("flightblocks").log(System.Logger.Level.WARNING,"Flash light disabled",ex);
        }
    }

    private static void draw(RenderLevelStageEvent event,List<Light> lights,Vec3 eye,RenderTarget main){
        if(copy==null||copy.width!=main.width||copy.height!=main.height){
            if(copy!=null)copy.destroyBuffers();
            copy=new TextureTarget(main.width,main.height,true,Minecraft.ON_OSX);
            if(main.isStencilEnabled())copy.enableStencil();
        }
        // The target cannot be read while it is drawn to.
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,copy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0,0,main.width,main.height,0,0,copy.width,copy.height,
            GL30.GL_COLOR_BUFFER_BIT|GL30.GL_DEPTH_BUFFER_BIT,GL30.GL_NEAREST);
        main.bindWrite(false);

        var previous=RenderSystem.getShader();
        shader.setSampler("SceneSampler",copy.getColorTextureId());
        shader.setSampler("DepthSampler",copy.getDepthTextureId());
        shader.safeGetUniform("InvMat").set(new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix()).invert());
        try{
            RenderSystem.setShader(()->shader);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE,GlStateManager.DestFactor.ONE);
            for(var l:lights){
                Vec3 p=l.at.subtract(eye);
                shader.safeGetUniform("LightPos").set((float)p.x,(float)p.y,(float)p.z);
                shader.safeGetUniform("LightColor").set((l.rgb>>16&255)/255f*l.power,(l.rgb>>8&255)/255f*l.power,(l.rgb&255)/255f*l.power);
                shader.safeGetUniform("Radius").set(l.radius);
                var quad=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION);
                quad.addVertex(-1,-1,0);quad.addVertex(1,-1,0);quad.addVertex(1,1,0);quad.addVertex(-1,1,0);
                BufferUploader.drawWithShader(quad.buildOrThrow());
            }
        }finally{
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.setShader(()->previous);
        }
    }
}
