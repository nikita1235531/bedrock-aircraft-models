package flightblocks;

import java.util.WeakHashMap;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

public final class BoardingAnimation {
    /** Players on their way into a vehicle or out of it. Ticks count from the packet, so nobody waits for the network. */
    private static final class Way{final Mount mount;int step;Way(Mount m){mount=m;}}
    private static final WeakHashMap<Player,Way> mounts=new WeakHashMap<>();
    static void receive(Climb.Track track){
        var mc=net.minecraft.client.Minecraft.getInstance();
        if(mc.level==null||!(mc.level.getEntity(track.player()) instanceof Player p))return;
        if(track.route()!=null)mounts.put(p,new Way(track.route()));else mounts.remove(p);
    }
    /** Walks the local player along the route after his own movement. Everyone else only needs the pose. */
    static void tick(net.minecraft.client.Minecraft mc){
        if(mc.level==null||mc.isPaused())return;
        for(var it=mounts.entrySet().iterator();it.hasNext();){
            var e=it.next();var p=e.getKey();var m=e.getValue();
            // The last picture stays until the server has seated him.
            if(++m.step>m.mount.total()+(m.mount.leaving()?0:20)||p.isRemoved()||p.isPassenger()&&m.step>3){it.remove();continue;}
            if(p!=mc.player||p.isPassenger())continue;
            p.setPos(m.mount.at(Math.min(m.step,m.mount.total())));p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.resetFallDistance();
            // The view follows the body gently, the mouse still works.
            if(!m.mount.leaving()||!m.mount.walking(m.step)){
                p.setYRot(p.getYRot()+Mth.wrapDegrees(m.mount.facing(m.step)-p.getYRot())*.13f);
                p.setXRot(p.getXRot()*.94f);
            }
        }
    }
    static void reset(){mounts.clear();}
    static boolean walking(Player p){return mounts.containsKey(p);}
    /** Draws the climbing figure in place of the stiff player model. False when he is not climbing. */
    static boolean figure(RenderPlayerEvent.Pre event){
        if(!(event.getEntity() instanceof net.minecraft.client.player.AbstractClientPlayer p)||p.isPassenger())return false;
        var way=mounts.get(p);
        if(way==null)return false;
        float t=event.getPartialTick();
        var m=way.mount;
        double now=Math.min(way.step+t,m.total());
        var pose=m.pose(now);
        var stack=event.getPoseStack();
        stack.pushPose();
        stack.translate(m.origin().x-Mth.lerp(t,p.xo,p.getX()),m.origin().y-Mth.lerp(t,p.yo,p.getY()),m.origin().z-Mth.lerp(t,p.zo,p.getZ()));
        if(Mount.jet(m.craft())){
            stack.translate(0,Frame.AXIS,0);
            stack.mulPose(Frame.attitude(m.yaw(),m.pitch(),m.roll()));
            stack.translate(0,-Frame.AXIS,0);
        }else stack.mulPose(Axis.YP.rotationDegrees(180-m.yaw()));
        // He watches his next hold while he climbs, and the way ahead on the ground.
        float head=pose.yaw(),nod=m.nod(now,pose);
        Figure.draw(p,pose,head,nod,stack,event.getMultiBufferSource(),event.getPackedLight());
        stack.popPose();
        return true;
    }
}
