package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.Vec2;

final class ViewRig {
    enum Mode { ORBIT, CHASE, SIDE, CINEMA, FIXED }
    Mode mode=Mode.ORBIT;
    Vec3 eye,arm,focus;
    private final FrameFilter filter=new FrameFilter();
    Vec2 angles=Vec2.ZERO;
    private double distance=10, wantedDistance=10, lens=64, wantedLens=64;
    private long last,hintUntil;
    private double playhead;
    void cinema() {
        mode = Mode.CINEMA;
        playhead = 0;
        wantedLens = 48;
        hint();
    }
    private float yaw,pitch,playerYaw,playerPitch;
    private int tick=-1;
    private float frame=-1;
    void reset(Entity entity){
        mode=Mode.ORBIT;
        var player=Minecraft.getInstance().player;
        playerYaw=player.getYRot(); playerPitch=player.getXRot();
        yaw=entity.getYRot();pitch=15;
        eye=arm=focus=null;filter.reset();last=0;tick=-1;
        distance=wantedDistance=10;lens=wantedLens=64;
        hint();
    }
    void hint(){hintUntil=System.nanoTime()+2800000000L;}
    boolean show(){return System.nanoTime()<hintUntil;}
    void cycle(Entity entity){
        if(mode==Mode.FIXED){reset(entity);return;}
        mode=Mode.values()[mode.ordinal()+1];
        if (mode == Mode.CINEMA) { cinema(); return; }
        wantedLens=64;
        hint();
    }
    void zoom(double delta){
        if(mode==Mode.ORBIT)wantedDistance=Math.clamp(wantedDistance*Math.pow(.84,delta),4,42);
        else wantedLens=Math.clamp(wantedLens-5*delta,22,90);
        hint();
    }
    double fov(){return lens;}
    void update(Entity e,float partial){
        if(tick==e.tickCount && frame==partial)return;
        tick=e.tickCount;frame=partial;
        long now=System.nanoTime();
        double dt=last==0?1:Math.clamp((now-last)*1e-9,0,.2);
        if (mode == Mode.CINEMA && last!=0) playhead += dt;
        last=now;
        double smooth=mode==Mode.CINEMA ? CinePath.damping(dt) : 1-Math.exp(-12*dt);
        distance+=(wantedDistance-distance)*smooth;lens+=(wantedLens-lens)*smooth;
        if(mode==Mode.FIXED && eye!=null){focus=filter.sample(e.getPosition(partial),dt);return;}
        this.focus=filter.sample(e.getPosition(partial),dt);
        Vec3 focus=this.focus.add(0,e.getBbHeight()*.5,0);
        Vec3 desired;
        if(mode==Mode.ORBIT){
            var player=Minecraft.getInstance().player;
            yaw+=net.minecraft.util.Mth.wrapDegrees(player.getYRot()-playerYaw);
            pitch=Math.clamp(pitch+player.getXRot()-playerPitch,-80f,80f);
            playerYaw=player.getYRot();playerPitch=player.getXRot();
            desired=Vec3.directionFromRotation(pitch,yaw).scale(-distance);
        }else{
            Vec3 v=filter.direction.multiply(1,0,1);
            Vec3 front=v.lengthSqr()<1e-6?Vec3.directionFromRotation(0,e.getYRot()):v.normalize();
            if (mode==Mode.CINEMA) {
                double az=CinePath.azimuth(playhead), el=CinePath.elevation(playhead);
                double radius=CinePath.radius(playhead);
                Vec3 side=new Vec3(front.z,0,-front.x);
                desired=side.scale(Math.sin(az)).subtract(front.scale(Math.cos(az)))
                    .scale(radius*Math.cos(el)).add(0,radius*Math.sin(el),0);
            } else desired=mode==Mode.SIDE?new Vec3(front.z*16,3.5,-front.x*16).add(front.scale(-1.5)):front.scale(-17).add(0,5,0);
        }
        arm=arm==null?desired:arm.lerp(desired,smooth);
        if(arm.lengthSqr()<9)arm=desired;
        eye=focus.add(arm);
        var hit=e.level().clip(new net.minecraft.world.level.ClipContext(focus,eye,net.minecraft.world.level.ClipContext.Block.VISUAL,net.minecraft.world.level.ClipContext.Fluid.NONE,e));
        if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)eye=hit.getLocation().lerp(focus,.05);
        Vec3 d=focus.subtract(eye);
        float nextYaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        angles=new Vec2(angles.x+net.minecraft.util.Mth.wrapDegrees(nextYaw-angles.x),(float)Math.toDegrees(Math.atan2(-d.y,Math.hypot(d.x,d.z))));
    }
}
