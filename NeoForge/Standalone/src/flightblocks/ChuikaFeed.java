package flightblocks;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.UUID;
import net.minecraft.client.*;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.player.cruisemissiles.entity.Mavic3TEntity;
import ru.player.cruisemissiles.client.gui.MavicRemoteView;

/** Read-only view of a locally tracked AMW drone. Never enters pilot mode. */
public final class ChuikaFeed {
    static final ResourceLocation IMAGE=FlightBlocks.id("chuika_live");
    private static TextureTarget target;
    public static boolean drawing;
    private static UUID link,frameId,selection;
    private static int entityId=-1;
    private static long next;
    static float fade,raise,previousRaise;
    static boolean disturbed;
    static float rangeNoise;
    static int noise;
    private static final Lens lens=new Lens();
    public static TextureTarget target(){return target;}

    static void clear(){
        ReceiverStatic.release();
        if(target!=null){
            Minecraft.getInstance().getTextureManager().release(IMAGE);
            target.destroyBuffers();
            target=null;
        }
        disturbed=false;
        rangeNoise=0;
        lens.reset();
        selection=link=frameId=null;
        entityId=-1;
        fade=raise=previousRaise=0;noise=0;next=0;
    }
    static void tick(Minecraft mc){
        if(mc.player==null||mc.level==null){clear();return;}
        var p=mc.player;
        var stack=p.getMainHandItem().getItem() instanceof Chuika?p.getMainHandItem():p.getOffhandItem();
        if(!(stack.getItem() instanceof Chuika)){clear();return;}
        boolean on=Chuika.powered(stack);
        if(noise>0)noise--;
        var id=Chuika.link(stack);
        if(!java.util.Objects.equals(selection,id)){
            clear();selection=link=id;
        }

        previousRaise=raise;
        boolean lifting=p.isUsingItem() && p.getUseItem()==stack;
        raise=Math.clamp(raise+(lifting?.18f:-.15f),0f,1f);
        fade=Math.clamp(fade+(on?.16f:-.2f),0f,1f);
        if(!on && fade<=0){clear();return;}
        if(Chuika.blocked(stack)){
            link=frameId=null;
            entityId=-1;
            return;
        }
        // Unpaired receivers use only entities already tracked on this client.
        if(selection==null && on && drone(mc)==null && (p.tickCount%8==0 || fade<.2f)){
            double best=Double.POSITIVE_INFINITY;
            for(var entity:mc.level.entitiesForRendering()){
                if(!(entity instanceof Mavic3TEntity d)||!d.isAlive()||!d.isKvn()||DroneLink.optical(d))continue;
                double distance=p.distanceToSqr(d);
                if(ReceiverRange.accepts(distance) && distance<best){
                    best=distance;
                    link=d.getUUID();
                    entityId=d.getId();
                }
            }
        }
        if(link==null)return;
        if(drone(mc)==null){
            frameId=null;
            if(selection==null){
                entityId=-1;
                link=null;
                return;
            }
            if(entityId!=-1 || p.tickCount%8==0){
                entityId=-1;
                for(var e:mc.level.entitiesForRendering())
                    if(e instanceof Mavic3TEntity && e.getUUID().equals(link)){entityId=e.getId();break;}
            }
        }
    }
    private static Mavic3TEntity drone(Minecraft mc){
        return entityId>=0 && mc.level.getEntity(entityId) instanceof Mavic3TEntity d && d.isAlive()
            && d.getUUID().equals(link) && !DroneLink.optical(d) && ReceiverRange.accepts(mc.player.distanceToSqr(d))?d:null;
    }
    static boolean live(ItemStack s){
        return !drawing && frameId!=null && target!=null && frameId.equals(link) && java.util.Objects.equals(selection,Chuika.link(s));
    }
    private static final class Lens extends Camera {
        void follow(Mavic3TEntity d,float f){
            setup(d.level(),d,false,false,f);
            if(d.isKvn()){
                var frame=d.renderFrame(f);
                var rotation=new Quaternionf(frame.rotation()).normalize();
                var offset=rotation.transform(new Vector3f(0,.1f,.215f));
                var angles=new Quaternionf().rotationY((float)Math.PI).mul(rotation).getEulerAnglesYXZ(new Vector3f());
                setPosition(frame.position().add(offset.x,offset.y,offset.z));
                setRotation(180-(float)Math.toDegrees(angles.y),-(float)Math.toDegrees(angles.x),(float)Math.toDegrees(angles.z));
            }else{
                float yaw=d.getViewYRot(f);
                setPosition(d.getPosition(f).add(0,.22,0).add(Vec3.directionFromRotation(0,yaw).scale(.1)));
                setRotation(yaw+d.gimbalYaw(f),d.gimbalPitch(f));
            }
        }
    }
    public static void frame(DeltaTracker delta){
        if(drawing || link==null || fade==0)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null || mc.isPaused() || mc.screen!=null)return;
        var d=drone(mc);
        if(d==null || DroneLink.optical(d) || MavicRemoteView.isActive() || !mc.level.hasChunkAt(d.blockPosition())){
            frameId=null;return;
        }
        rangeNoise=ReceiverRange.noise(mc.player.distanceToSqr(d));
        disturbed=DroneLink.interference(d);
        if(!mc.options.getCameraType().isFirstPerson())return;
        long now=System.nanoTime();
        if(now<next)return;
        next=now+83_333_333L;
        var main=mc.getMainRenderTarget();
        var gr=mc.gameRenderer;
        var projection=new Matrix4f(RenderSystem.getProjectionMatrix());
        mc.getProfiler().push("chuika");
        try{
            if(target==null){
                target=new TextureTarget(480,360,true,Minecraft.ON_OSX);
                mc.getTextureManager().register(IMAGE,new AbstractTexture(){
                    @Override public int getId(){return target.getColorTextureId();}
                    @Override public void load(ResourceManager resources){}
                    @Override public void releaseId(){} // TextureTarget owns the GL allocation.
                });
            }
            drawing=true;
            lens.follow(d,delta.getGameTimeDeltaPartialTick(false));
            var view=new Matrix4f().rotation(lens.rotation().conjugate(new Quaternionf()));
            var proj=new Matrix4f().perspective((float)Math.toRadians(ru.player.cruisemissiles.client.MavicCameraSettings.verticalFov(4d/3)),4f/3,.05f,Math.max(64,gr.getDepthFar()));
            target.bindWrite(true);
            gr.resetProjectionMatrix(proj);
            mc.levelRenderer.prepareCullFrustum(lens.getPosition(),view,proj);
            mc.levelRenderer.renderLevel(delta,false,lens,gr,gr.lightTexture(),view,proj);
            if(frameId==null)noise=9;
            frameId=link;
        }finally{
            drawing=false;
            gr.resetProjectionMatrix(projection);
            main.bindWrite(true);
            mc.getProfiler().pop();
        }
    }
}
