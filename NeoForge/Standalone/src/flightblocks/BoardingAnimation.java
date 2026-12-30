package flightblocks;

import java.util.WeakHashMap;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

public final class BoardingAnimation {
    /** One player on his way. Ticks count from the packet, so the route runs evenly whatever the network does. */
    private static final class Motion{
        final Climb.Route route;final int walk,ladder,cross;final int rungs;int step;
        Motion(Climb.Route r){
            route=r;
            int[] t=r.ticks();
            walk=r.leaving()?t[3]:t[0];ladder=r.leaving()?t[2]:t[1];cross=r.leaving()?t[0]+t[1]:t[2]+t[3];
            double high=Math.abs(r.points()[1].y-r.points()[2].y);
            rungs=Math.max(2,(int)Math.round((r.leaving()?Math.abs(r.points()[2].y-r.points()[3].y):high)/.40));
        }
        float now(float t){return step+t-Climb.ROUND*.5f;}
        /** How far he is up the ladder, 0 at the ground. */
        float height(float t){return Mth.clamp(route.leaving()?1-(now(t)-cross)/ladder:(now(t)-walk)/ladder,0,1);}
        /** Way over the sill: 0 on the ladder, 1 in the seat. */
        float inside(float t){return Mth.clamp(route.leaving()?1-now(t)/cross:(now(t)-walk-ladder)/cross,0,1);}
        /** How much of the pose is ours. The plain walk takes the rest. */
        float weight(float t){return route.leaving()?1-ease((now(t)-cross-ladder)/7f):ease((now(t)-walk+7)/8f);}
        /** The body comes round to the nose while the second leg follows, on the way out before the first leg leaves. */
        float turned(float t){return span(inside(t),route.leaving()?.45f:.35f,route.leaving()?.95f:.85f);}
    }
    private static final WeakHashMap<Player,Motion> motion=new WeakHashMap<>();
    /** Players on their way into a ground vehicle or out of it. */
    private static final class Way{final Mount mount;int step;Way(Mount m){mount=m;}}
    private static final WeakHashMap<Player,Way> mounts=new WeakHashMap<>();
    private static float ease(float t){t=Mth.clamp(t,0,1);return t*t*(3-2*t);}
    private static float span(float t,float a,float b){return ease((t-a)/(b-a));}
    /** Rises from a to b and falls again to c. */
    private static float bump(float t,float a,float b,float c){return t<b?span(t,a,b):1-span(t,b,c);}
    static void receive(Climb.Track track){
        var mc=net.minecraft.client.Minecraft.getInstance();
        if(mc.level==null||!(mc.level.getEntity(track.player()) instanceof Player p))return;
        if(track.route()==null||track.route().ticks().length!=4)motion.remove(p);
        else motion.put(p,new Motion(track.route()));
        if(track.route()!=null&&track.route().mount()!=null)mounts.put(p,new Way(track.route().mount()));else mounts.remove(p);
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
        for(var it=motion.entrySet().iterator();it.hasNext();){
            var e=it.next();var p=e.getKey();var m=e.getValue();
            if(++m.step>m.route.total()+(p==mc.player&&!m.route.leaving()?20:0)||p.isRemoved()||p.isPassenger()&&m.step>3){it.remove();continue;}
            if(p!=mc.player||p.isPassenger())continue;
            var at=m.route.at(m.step);
            p.setPos(at);p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.resetFallDistance();
            int left=m.route.total()-m.step;
            if(!m.route.leaving()&&m.step>=m.route.turn()){
                // The view comes round to the nose of the aircraft by the time the pilot sits.
                float share=2f/(left+2);
                p.setYRot(p.getYRot()+Mth.wrapDegrees(m.route.yaw()-p.getYRot())*Math.min(1,share));
                p.setXRot(p.getXRot()*(1-Math.min(1,share)));
            }
        }
    }
    static void reset(){motion.clear();mounts.clear();}
    static boolean walking(Player p){return motion.containsKey(p)||mounts.containsKey(p);}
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
        stack.mulPose(Axis.YP.rotationDegrees(180-m.yaw()));
        // He watches his next hold while he climbs, and the way ahead on the ground.
        float head=pose.yaw(),nod=m.walking(now)?4:pose.lean()>.6?-22:pose.limbs()[3].y>pose.hip().y+.45?-14:12;
        Figure.draw(p,pose,head,nod,stack,event.getMultiBufferSource(),event.getPackedLight());
        stack.popPose();
        return true;
    }
    private static Motion current(Player p){
        Motion m=motion.get(p);
        return m==null||p.isPassenger()?null:m;
    }
    static void face(RenderPlayerEvent.Pre event){
        Player p=event.getEntity();
        Motion m=current(p);
        if(m==null)return;
        float t=event.getPartialTick(),w=m.weight(t),body=Mth.rotLerp(t,p.yBodyRotO,p.yBodyRot);
        float facing=m.route.yaw()-90*m.route.side()*(1-m.turned(t));
        var pose=event.getPoseStack();
        // Every pull lifts him a little faster than the even route, and the weight goes over to the leg that stands.
        float beat=m.height(t)*m.rungs,free=1-m.inside(t);
        float pull=-Mth.sin(beat*Mth.TWO_PI)*.045f*free*w,sway=Mth.sin(beat*Mth.PI)*.05f*free*w;
        float round=Mth.wrapDegrees(body-facing)*w;
        pose.mulPose(Axis.YP.rotationDegrees(round));
        pose.mulPose(Axis.YP.rotationDegrees(-body));
        pose.translate(sway,pull,0);
        pose.mulPose(Axis.YP.rotationDegrees(body));
    }

    /** One limb on the ladder. Half the cycle it holds a rung while the body goes past, then it reaches for the next. */
    private static float grip(float cycle){cycle-=Mth.floor(cycle);return cycle<.5f?1-2*cycle:ease(2*cycle-1);}
    private static float lift(float cycle){cycle-=Mth.floor(cycle);return cycle<.5f?0:Mth.sin((cycle-.5f)*Mth.TWO_PI);}

    public static void apply(PlayerModel<?> model,LivingEntity entity,float time){
        if(!(entity instanceof Player p))return;
        Motion m=current(p);
        if(m==null)return;
        float t=Mth.clamp(time-p.tickCount,0,1),w=m.weight(t),in=m.inside(t);
        boolean out=m.route.leaving(),cab=m.route.cab();
        float beat=m.height(t)*m.rungs*.5f,ladder=1-span(in,0,.22f);
        float[] armX=new float[2],armY=new float[2],armZ=new float[2],legX=new float[2],legZ=new float[2];
        for(int i=0;i<2;i++){
            int side=i==0?-1:1;                                  // left, right
            float hand=beat+i*.5f+(out?.12f:0),foot=beat+(1-i)*.5f;   // opposite hand and foot go together, feet lead on the way down
            // Hold: the angle follows the rung past the shoulder. Reach: the hand comes off, swings out and takes the next.
            float reach=grip(hand),up=.06f+.80f*reach;
            armX[i]=-(Mth.HALF_PI+(float)Math.asin(up))+.34f*lift(hand);
            armY[i]=-side*.10f;armZ[i]=side*(.05f+.24f*lift(hand));
            if(cab){
                // One hand stays on the grab rail beside the door, the other pushes off the door.
                float rise=m.height(t);
                armX[i]=i==1?-2.75f+1.25f*rise:-1.25f+.45f*rise+.15f*Mth.sin(rise*Mth.PI);
                armY[i]=i==1?-.18f:-.35f;armZ[i]=side*.10f;
            }
            legX[i]=-(float)Math.acos(1-(.04f+.40f*grip(foot)))-.30f*lift(foot);
            legZ[i]=side*.05f;
        }
        float bodyX=.12f+.05f*Mth.sin(beat*Mth.TWO_PI*2),headX=out?.42f:-.42f+.25f*m.height(t),headY=out?.35f*Mth.sin(m.height(t)*Mth.PI):0;

        // Over the sill. The leg on the side of the nose goes first, the other one follows, then he sinks into the seat.
        int first=m.route.side()>=0?0:1;
        float a=1-ladder;
        if(a>0){
            float one=out?1-span(in,.18f,.50f):span(in,.08f,.38f),two=out?1-span(in,.05f,.32f):span(in,.40f,.72f);
            if(out){one=1-one;two=1-two;}
            float sit=span(in,.66f,1);
            float over1=bump(in,.06f,.26f,.52f),over2=bump(in,.36f,.56f,.80f);
            float[] over=first==0?new float[]{over1,over2}:new float[]{over2,over1};
            float[] done=first==0?new float[]{one,two}:new float[]{two,one};
            for(int i=0;i<2;i++){
                int side=i==0?-1:1;
                float legs=-.10f-1.45f*over[i]-1.36f*sit*(1-over[i]);
                legX[i]=Mth.lerp(a,legX[i],legs);
                legZ[i]=Mth.lerp(a,legZ[i],side*(.05f+.30f*over[i]*(1-sit)+.04f*done[i]));
                // Both hands press on the frame and carry the weight, then go to the stick and the throttle.
                float push=bump(in,.10f,.60f,.95f);
                armX[i]=Mth.lerp(a,armX[i],Mth.lerp(sit,-.95f+.40f*push,-1.1f));
                armY[i]=Mth.lerp(a,armY[i],-side*.05f*(1-sit));
                armZ[i]=Mth.lerp(a,armZ[i],side*.42f*push*(1-sit));
                if(cab&&i==0)armX[i]=Mth.lerp(bump(in,.62f,.80f,1),armX[i],-1.45f);   // pulls the door to
            }
            float duck=cab?.55f*bump(in,.02f,.30f,.75f):0;
            bodyX=Mth.lerp(a,bodyX,(.34f*bump(in,.05f,.35f,.85f)+duck)*(1-sit*.6f));
            headX=Mth.lerp(a,headX,.45f*bump(in,.05f,.45f,.95f)+duck*.4f);
            headY=Mth.lerp(a,headY,out?-m.route.side()*.75f*bump(in,.40f,.80f,1.2f):0);
        }
        // A bent landing at the foot of the ladder.
        if(out){
            float land=bump(m.now(t)-m.cross-m.ladder,-3,1,7);
            bodyX+=.22f*land;legX[0]-=.35f*land;legX[1]-=.20f*land;
        }
        model.head.xRot=Mth.lerp(w,model.head.xRot,headX);
        model.head.yRot=Mth.lerp(w,model.head.yRot,headY);
        model.body.xRot=Mth.lerp(w,model.body.xRot,bodyX);
        model.body.yRot*=1-w;
        for(int i=0;i<2;i++){
            var arm=i==0?model.leftArm:model.rightArm;var leg=i==0?model.leftLeg:model.rightLeg;int side=i==0?-1:1;
            arm.xRot=Mth.lerp(w,arm.xRot,armX[i]);arm.yRot=Mth.lerp(w,arm.yRot,-armY[i]);arm.zRot=Mth.lerp(w,arm.zRot,armZ[i]);
            leg.xRot=Mth.lerp(w,leg.xRot,legX[i]);leg.yRot=Mth.lerp(w,leg.yRot,side*.06f);leg.zRot=Mth.lerp(w,leg.zRot,legZ[i]);
            // The torso turns about the neck, so the hips swing back. Keep the legs under it.
            leg.z=Mth.lerp(w,leg.z,.1f+12*Mth.sin(bodyX));leg.y=Mth.lerp(w,leg.y,12*Mth.cos(bodyX));
        }
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }
}
