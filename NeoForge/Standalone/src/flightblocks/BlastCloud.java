package flightblocks;

import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** Bounded, client-only presentation. One message per impact, no extra damage. */
final class BlastCloud {
    private static final ArrayDeque<BlastCloud> clouds=new ArrayDeque<>();
    private final ClientLevel world;
    private final Vec3 center;
    private final double size;
    private final boolean air,water;
    private int age;

    private BlastCloud(ClientLevel world,FlightLink.Burst b){
        this.world=world;
        center=b.center();
        size=Math.clamp(b.power()/4.,.5,1.5);
        air=b.air();
        water=world.getFluidState(net.minecraft.core.BlockPos.containing(center)).is(net.minecraft.tags.FluidTags.WATER);
    }
    static void add(FlightLink.Burst b){
        var level=Minecraft.getInstance().level;
        if(level==null||!Float.isFinite(b.power())||!Double.isFinite(b.center().lengthSqr()))return;
        if(clouds.size()>=16)clouds.removeFirst();
        clouds.addLast(new BlastCloud(level,b));
    }
    static void tick(Minecraft mc){
        if(mc.isPaused())return;
        clouds.removeIf(c->c.world!=mc.level||c.advance(mc.gameRenderer.getMainCamera().getPosition()));
    }
    private void emit(ParticleOptions type,Vec3 at,Vec3 motion){
        world.addParticle(type,false,at.x,at.y,at.z,motion.x,motion.y,motion.z);
    }
    private boolean advance(Vec3 eye){
        double dist=center.distanceToSqr(eye);
        int count=dist>96*96?4:dist>48*48?8:16;
        count=Math.min(24,count*PresentationOptions.quality/2);
        var rng=world.random;
        if(!water&&age>0&&age<=6&&dist<96*96&&PresentationOptions.quality>1){
            double radius=size*(1+age*1.12);
            for(int i=0;i<count;i++){
                double a=(i+.5*(age%2))*Math.PI*2/count;
                Vec3 ray=new Vec3(Math.cos(a),0,Math.sin(a));
                emit(ParticleTypes.POOF,center.add(ray.scale(radius)),ray.scale(.11));
            }
        }
        if(age==2&&!air&&!water&&dist<96*96)GroundMarks.add(world,center,size);
        if(age==0){
            emit(ParticleTypes.EXPLOSION,center,Vec3.ZERO);
            if(!water)emit(ParticleTypes.FLASH,center,Vec3.ZERO);
            for(int i=0;i<count;i++){
                double angle=i*Math.PI*2/count;
                Vec3 ray=new Vec3(Math.cos(angle),air?rng.nextDouble()-.5:.08,Math.sin(angle));
                emit(water?ParticleTypes.SPLASH:air?ParticleTypes.CRIT:ParticleTypes.CLOUD,
                    center.add(ray.scale(size)),ray.scale(.48*size));
                if(!water)emit(ParticleTypes.ELECTRIC_SPARK,center,
                    ray.scale(.7*size).add(0,rng.nextDouble()*.45,0));
            }
        }
        if(age<5||age%3==0){
            for(int i=0;i<Math.max(1,count/(age<5?2:4));i++){
                double r=size*(.35+rng.nextDouble())*(1+age*.07);
                double angle=rng.nextDouble()*2*Math.PI;
                Vec3 drift=new Vec3(Math.sin(angle)*r,.2+age*(air?.025:.12),Math.cos(angle)*r);
                Vec3 at=center.add(drift);
                if(water)emit(ParticleTypes.BUBBLE,at,drift.scale(.1));
                else{
                    if(age<4)emit(ParticleTypes.FLAME,at,drift.scale(.18));
                    emit(age<8?ParticleTypes.LARGE_SMOKE:ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        at,drift.scale(.025).add(0,.04,0));
                }
            }
        }
        return ++age>=(water?6:air?12:28);
    }
}
