package flightblocks;

import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

final class CombatParticles {
    private static final SimpleParticleType GLINT=ParticleTypes.END_ROD,SPARK=ParticleTypes.ELECTRIC_SPARK,
        SMOKE=ParticleTypes.SMOKE,LAUNCH=ParticleTypes.CLOUD;
    private static int budget;
    static void updateSmoke(Minecraft mc){budget=64*PresentationOptions.quality;}
    // Direct creation allows per-particle size and lifetime. Respect client settings and distance.
    private static void puff(Minecraft mc,SimpleParticleType type,Vec3 p,Vec3 v,float size,int life){
        if(mc.level==null||mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(p)>96*96)return;
        switch(mc.options.particles().get()){
            case MINIMAL -> {return;}
            case DECREASED -> {if(mc.level.random.nextBoolean())return;}
            default -> {}
        }
        if(budget<=0)return;
        budget--;
        var particle=mc.particleEngine.createParticle(type,p.x,p.y,p.z,v.x,v.y,v.z);
        if(particle!=null){
            particle.scale(size);
            particle.setLifetime(Math.min(life,particle.getLifetime()));
        }
    }

    static void flare(Minecraft mc,FlarePath path,int age){
        if(age==path.delay()){
            puff(mc,GLINT,path.at(age),path.kick().scale(.24).add(0,.1,0),.8f,7);
            return;
        }
        // Keep the smoke behind the hot core, even when the aircraft is moving fast.
        var p=path.at(Math.max(path.delay(),age-.65));
        var drift=path.kick().scale(.035).add(0,.04,0);
        puff(mc,SMOKE,p,drift,SMOKE==ParticleTypes.SMOKE?1f:.24f,10);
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
        puff(mc,SMOKE,point,new Vec3(0,style.lift,0),SMOKE==ParticleTypes.SMOKE?density:.28f*density,style.life/2);
    }

    static void muzzle(Jet jet){
        var mc=Minecraft.getInstance();
        var pose=jet.rotation(1);
        Vec3 muzzle=jet.position().add(Jet.transform(Cannon.muzzle(jet.variant),pose));
        Vec3 forward=new Vec3(pose.transform(new org.joml.Vector3f(0,0,-1)));
        Vec3 side=new Vec3(pose.transform(new org.joml.Vector3f(1,0,0)));
        float scale=switch(JetMix.gun(jet.variant)){case "giat"->1.35f;case "vulcan"->.78f;default->1;};
        Vec3 flash=muzzle.add(forward.scale(.32*scale));
        puff(mc,GLINT,flash,forward.scale(.09),scale*.62f,2);
        if(PresentationOptions.quality>1)
            puff(mc,ParticleTypes.SMALL_FLAME,flash.add(forward.scale(.19)),forward.scale(.23),scale,3);
        puff(mc,ParticleTypes.FLAME,flash,forward.scale(.17),.8f*scale,3);
        for(int sign=-1;sign<=1;sign+=2){
            double spread=.06+jet.level().random.nextDouble()*.09;
            puff(mc,SPARK,flash,forward.scale(.22).add(side.scale(sign*spread)),.42f,4);
        }
        // A single short wisp per round, swept aft by the slipstream.
        double speed=Math.min(1,jet.flightVelocity().length()/5);
        puff(mc,ParticleTypes.SMOKE,muzzle,forward.scale(-.04-.16*speed).add(0,.045,0),.65f*scale,12);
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
