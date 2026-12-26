package flightblocks;

import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Local sprite clouds and bright streaks. No particle payloads or third-party registry. */
final class CombatParticles {
    private static final SimpleParticleType GLINT=ParticleTypes.END_ROD,SPARK=ParticleTypes.ELECTRIC_SPARK,
        SMOKE=ParticleTypes.SMOKE,LAUNCH=ParticleTypes.CLOUD;
    private record Streak(Vec3 origin,Vec3 velocity,long birth,int life,float width,boolean hot){}
    private static final ArrayDeque<Streak> sparks=new ArrayDeque<>();
    private static java.lang.ref.WeakReference<Object> world=new java.lang.ref.WeakReference<>(null);
    private static int budget;

    static void updateSmoke(Minecraft mc){
        if(world.get()!=mc.level){
            sparks.clear();
            world=new java.lang.ref.WeakReference<>(mc.level);
        }
        budget=96;
        if(mc.level!=null){
            long now=mc.level.getGameTime();
            sparks.removeIf(s->now-s.birth>=s.life);
        }
    }

    private static void puff(Minecraft mc,SimpleParticleType type,Vec3 p,Vec3 v,float size,int life){
        if(mc.level==null||mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(p)>128*128)return;
        if(world.get()!=mc.level)updateSmoke(mc);
        switch(mc.options.particles().get()){
            case MINIMAL -> {return;}
            case DECREASED -> {if(mc.level.random.nextBoolean())return;}
            default -> {}
        }
        if(budget<=0)return;
        budget--;
        if(type==GLINT||type==SPARK){
            if(sparks.size()>=256)sparks.removeFirst();
            sparks.addLast(new Streak(p,v,mc.level.getGameTime(),life,.034f*size,type==GLINT));
            return;
        }
        var particle=mc.particleEngine.createParticle(type,p.x,p.y,p.z,v.x,v.y,v.z);
        if(particle==null)return;
        if(type==SMOKE||type==LAUNCH){
            float shade=(type==LAUNCH?.77f:.64f)+mc.level.random.nextFloat()*.10f;
            particle.setColor(shade,shade+.018f,shade+.038f);
            particle.setParticleSpeed(v.x,v.y,v.z);
            if(particle instanceof SingleQuadParticle quad){
                float radius=quad.getQuadSize(1);
                size=Math.min(.32f,size*(type==LAUNCH?.39f:.26f))/Math.max(.01f,radius);
            }
        }
        particle.scale(size);
        particle.setLifetime(life);
    }

    static void render(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(sparks.isEmpty()||mc.level==null||world.get()!=mc.level)return;
        var buffers=mc.renderBuffers().bufferSource();
        var type=net.minecraft.client.renderer.RenderType.debugQuads();
        var out=buffers.getBuffer(type);
        var eye=event.getCamera().getPosition();
        var mat=event.getPoseStack().last().pose();
        double now=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for(var s:sparks){
            double t=now-s.birth;
            if(t<0||t>=s.life)continue;
            double fade=1-t/s.life;
            Vec3 tip=s.origin.subtract(eye).add(s.velocity.scale(t)).add(0,-.013*t*t,0);
            Vec3 tail=tip.subtract(s.velocity.add(0,-.026*t,0).scale(.72));
            Vec3 side=tip.cross(tail).normalize().scale(s.width*fade);
            int color=((int)(255*fade)<<24)|(s.hot?0xffe6a3:0xffae51);
            LaunchTrail.ribbon(out,mat,tail,tip,side.scale(.15),side,color);
            LaunchTrail.ribbon(out,mat,tail,tip,side,side.scale(2.6),((int)(55*fade)<<24)|0xff630c);
        }
        buffers.endBatch(type);
    }

    static void flare(Minecraft mc,FlarePath path,int age){
        if(age==path.delay()){
            puff(mc,GLINT,path.at(age),path.kick().scale(.24).add(0,.1,0),.8f,7);
            return;
        }
        // Keep the smoke behind the hot core, even when the aircraft is moving fast.
        var p=path.at(Math.max(path.delay(),age-.65));
        var drift=path.kick().scale(.035).add(0,.04,0);
        puff(mc,SMOKE,p,drift,1f,10);
    }

    static void ignition(Minecraft mc,Vec3 tail,Vec3 back,MotorStyle style){
        var rng=mc.level.random;
        int sparks=style.flash==MotorStyle.F.STAR?12:Math.round(style.size*17);
        for(int i=0;i<sparks;i++){
            double d=style.size;
            Vec3 v=back.scale(style.length*.13).add((rng.nextDouble()-.5)*d,(rng.nextDouble()-.5)*d,(rng.nextDouble()-.5)*d);
            if(style.jet!=MotorStyle.J.HAZE)puff(mc,GLINT,tail,v,.7f,style.duration+2);
            if(i%2==0)puff(mc,LAUNCH,tail.add(v),v.scale(.5),.55f*style.density,style.life/2);
        }
    }
    static void wake(Minecraft mc,Vec3 point,float density,MotorStyle style){
        puff(mc,SMOKE,point,new Vec3(0,style.lift,0),density,style.life/2);
    }

    static void muzzle(Jet jet){
        var mc=Minecraft.getInstance();
        var pose=jet.rotation(1);
        Vec3 muzzle=jet.position().add(Jet.transform(Cannon.muzzle(jet.variant),pose));
        Vec3 forward=new Vec3(pose.transform(new org.joml.Vector3f(0,0,-1)));
        Vec3 side=new Vec3(pose.transform(new org.joml.Vector3f(1,0,0)));
        Vec3 flash=muzzle.add(forward.scale(.32));
        puff(mc,ParticleTypes.FLAME,flash,forward.scale(.17),.8f,3);
        for(int sign=-1;sign<=1;sign+=2){
            double spread=.06+jet.level().random.nextDouble()*.09;
            puff(mc,SPARK,flash,forward.scale(.22).add(side.scale(sign*spread)),.42f,4);
        }
        // A single short wisp per round, swept aft by the slipstream.
        double speed=Math.min(1,jet.flightVelocity().length()/5);
        puff(mc,ParticleTypes.SMOKE,muzzle,forward.scale(-.04-.16*speed).add(0,.045,0),.65f,9);
    }

    static void ember(Vec3 point,Vec3 drift){
        puff(Minecraft.getInstance(),SPARK,point,drift,1.3f,12);
    }

    static void impact(Vec3 point,Vec3 incoming){
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        var random=mc.level.random;
        Vec3 back=incoming.normalize().scale(-.12);
        for(int i=0;i<5;i++){
            Vec3 v=back.add((random.nextDouble()-.5)*.32,random.nextDouble()*.19,(random.nextDouble()-.5)*.32);
            puff(mc,SPARK,point.add(back.scale(.35)),v,.72f,7);
        }
    }
}
