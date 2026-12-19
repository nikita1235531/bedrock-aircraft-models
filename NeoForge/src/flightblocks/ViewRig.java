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
    private Vec3 releaseArm;
    private double releaseSeconds;

    void departure(FlightPlane plane,Entity e){
        Vec3 front=Vec3.directionFromRotation(0,plane.getYRot());
        Vec3 side=new Vec3(front.z,0,-front.x);
        double sign=e.position().subtract(plane.position()).dot(side)<0?-1:1;
        releaseArm=side.scale(sign*7).subtract(front.scale(2)).add(0,-1.4,0);
        releaseSeconds=0;
        lens=66;
    }
    private double playhead,blendTime;
    private Mode transitionMode;
    private Vec3 transitionArm;
    void cinema() {
        mode = Mode.CINEMA;
        playhead = 0;
        wantedLens = 48;
        hint();
    }
    private float yaw,pitch,playerYaw,playerPitch;
    private long tick=-1;
    private float frame=-1;
    void reset(Entity entity){
        boolean resume=eye!=null && focus!=null && FlightMap.active();
        releaseArm=null;
        mode=Mode.ORBIT;
        var player=Minecraft.getInstance().player;
        playerYaw=player.getYRot(); playerPitch=player.getXRot();
        yaw=entity.getYRot();pitch=15;
        if(resume){
            arm=eye.subtract(focus.add(0,entity.getBbHeight()*.5,0));
            wantedDistance=10;wantedLens=54;
        }else{
            eye=arm=focus=null;filter.reset();last=0;tick=-1;
            distance=wantedDistance=10;lens=wantedLens=64;
        }
        hint();
    }
    void follow(Entity entity) {
        eye=arm=focus=null;transitionMode=null;transitionArm=null;
        reset(entity);
        mode = Mode.CHASE;
        lens = wantedLens = 54;
    }
    void hint(){hintUntil=System.nanoTime()+2800000000L;}
    boolean show(){return System.nanoTime()<hintUntil;}
    void cycle(Entity entity){
        releaseArm=null;
        if(mode==Mode.SIDE || mode==Mode.FIXED || mode==Mode.CINEMA){reset(entity);return;}
        mode=mode==Mode.ORBIT ? Mode.CHASE : Mode.SIDE;
        wantedLens=54;
        hint();
    }
    void zoom(double delta){
        if(mode==Mode.ORBIT)wantedDistance=Math.clamp(wantedDistance*Math.pow(.84,delta),4,42);
        else wantedLens=Math.clamp(wantedLens-5*delta,22,90);
        hint();
    }
    double fov(){return lens;}
    void update(Entity e,float partial){
        long nowTick=e.level().getGameTime();
        if(tick==nowTick && frame==partial)return;
        tick=nowTick;frame=partial;
        long now=System.nanoTime();
        double dt=last==0?1:Math.clamp((now-last)*1e-9,0,.2);
        if (mode == Mode.CINEMA && last!=0) playhead += dt;
        last=now;
        double smooth=mode==Mode.CINEMA ? CinePath.damping(dt) : 1-Math.exp(-12*dt);
        distance+=(wantedDistance-distance)*smooth;lens+=(wantedLens-lens)*smooth;

        // Match EntityRenderDispatcher and FlightMap.shift even when AMW updates xo separately.
        Vec3 rendered=StormRenderer.visualPosition(e,partial);
        boolean attached = e instanceof StormEntity || StormRenderer.usesSkin(e);
        this.focus = attached ? rendered : filter.sample(rendered, dt);
        Vec3 focus=this.focus.add(0,e.getBbHeight()*.5,0);
        if (mode == Mode.FIXED && eye != null) {
            transitionMode=mode;transitionArm=null;
            angles = ChaseView.aim(eye, focus, angles);
            return;
        }
        Vec3 desired;
        if(mode==Mode.ORBIT){
            var player=Minecraft.getInstance().player;
            yaw+=net.minecraft.util.Mth.wrapDegrees(player.getYRot()-playerYaw);
            pitch=Math.clamp(pitch+player.getXRot()-playerPitch,-80f,80f);
            playerYaw=player.getYRot();playerPitch=player.getXRot();
            desired=Vec3.directionFromRotation(pitch,yaw).scale(-distance);
        }else{
            Vec3 facing = attached ? StorePose.facing(e, partial, StormRenderer.presentation(e, partial)) : filter.direction;
            Vec3 v=facing.multiply(1,0,1);
            if (v.lengthSqr() < .001) v = e.getDeltaMovement().multiply(1,0,1);
            Vec3 front = v.lengthSqr() < .001 ? Vec3.directionFromRotation(0,e.getYRot()) : v.normalize();
            if (mode==Mode.CINEMA) {
                double az=CinePath.azimuth(playhead), el=CinePath.elevation(playhead);
                double radius=CinePath.radius(playhead);
                Vec3 side=new Vec3(front.z,0,-front.x);
                desired=side.scale(Math.sin(az)).subtract(front.scale(Math.cos(az)))
                    .scale(radius*Math.cos(el)).add(0,radius*Math.sin(el),0);
            } else if (mode == Mode.SIDE) {
                desired = new Vec3(front.z, .2, -front.x).add(front.scale(-.15)).normalize().scale(10);
            } else {
                Vec3 heading = facing.lengthSqr() > .001 ? facing : e.getDeltaMovement().normalize();
                double tilt = Math.clamp(Math.asin(Math.clamp(heading.y,-1.,1.)), -.95, .95);
                desired = ChaseView.trailing(front,tilt);
            }
        }
        if(releaseArm!=null){
            if(mode!=Mode.CHASE)releaseArm=null;
            else{
                if(dt<1)releaseSeconds+=dt;
                desired=ChaseView.blend(releaseArm,desired,ViewTransition.ease((releaseSeconds-.38)*.33));
                if(releaseSeconds>=2)releaseArm=null;
            }
        }
        if (transitionMode!=mode){
            transitionMode=mode;
            transitionArm=arm;
            blendTime=0;
        }
        blendTime+=Math.min(dt,.05);
        if(transitionArm!=null && blendTime<.52)
            arm=ChaseView.blend(transitionArm,desired,ViewTransition.ease(blendTime));
        else arm=ChaseView.blend(arm,desired,smooth);
        eye=focus.add(arm);
        var hit=e.level().clip(new net.minecraft.world.level.ClipContext(focus,eye,net.minecraft.world.level.ClipContext.Block.VISUAL,net.minecraft.world.level.ClipContext.Fluid.NONE,e));
        if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)eye=hit.getLocation().lerp(focus,.05);
        angles=ChaseView.aim(eye,focus,angles);
    }
}
