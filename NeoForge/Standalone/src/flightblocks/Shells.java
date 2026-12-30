package flightblocks;

import java.util.ArrayDeque;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

/** Cannon shells in flight. Every one has its own path, drops, slows down, skips off the ground and loses its force with its speed. */
final class Shells {
    /** speed in blocks per tick, damage of a hit on an aircraft and on anything else, shells per tick, one tracer in so many, its colour. */
    enum Gun {
        GSH("gsh",24,5.5f,9,1.25f,2,0x62ff3a,true),
        GIAT("giat",25.5,3.8f,8,2.1f,3,0xff5a22,true),
        VULCAN("vulcan",26,2.4f,6,3,4,0xff4a1e,false),
        TWIN("twin",24,4,5,2,3,0x62ff3a,true);
        final String id;final double speed;final float jet,other,rate;final int tracer,rgb;final boolean explosive;
        Gun(String id,double speed,float jet,float other,float rate,int tracer,int rgb,boolean explosive){
            this.id=id;this.speed=speed;this.jet=jet;this.other=other;this.rate=rate;this.tracer=tracer;this.rgb=rgb;this.explosive=explosive;
        }
        static Gun of(int variant){return variant==FlightBlocks.RAFALE?GIAT:variant==FlightBlocks.F16C||variant==FlightBlocks.F22?VULCAN:GSH;}
    }
    /** Who may be hit, how the path meets it, and what a hit does. force: 1 at the muzzle, less when the shell is slow. */
    interface Rules {
        boolean eligible(Entity e);
        double entry(Entity e,Vec3 from,Vec3 to);
        void damage(ServerLevel level,Entity e,Vec3 point,Vec3 velocity,float force,UUID owner);
    }
    private record Shell(Vec3 at,Vec3 velocity,double left,boolean tracer,int skips,UUID owner){}

    private final Gun gun;
    private final ArrayDeque<Shell> shells=new ArrayDeque<>();
    private int count;
    Shells(Gun gun){this.gun=gun;}
    boolean isEmpty(){return shells.isEmpty();}
    void add(Vec3 muzzle,Vec3 velocity,double range,UUID owner){
        if(shells.size()>=400)shells.removeFirst();
        shells.addLast(new Shell(muzzle,velocity,range,count++%gun.tracer==0,0,owner));
    }
    void tick(ServerLevel level,Entity source,Rules rules){
        if(shells.isEmpty())return;
        AABB all=null;
        for(var s:shells){
            var box=new AABB(s.at,s.at.add(s.velocity));
            all=all==null?box:all.minmax(box);
        }
        // One look at the entities for the whole stream.
        List<Entity> near=level.getEntities(source,all.inflate(13),rules::eligible);
        for(int i=shells.size();i>0;i--)advance(level,source,rules,near,shells.removeFirst());
    }
    private static boolean loaded(ServerLevel level,Vec3 p){return level.getChunkSource().getChunkNow(BlockPos.containing(p).getX()>>4,BlockPos.containing(p).getZ()>>4)!=null;}

    private void advance(ServerLevel level,Entity source,Rules rules,List<Entity> near,Shell shell){
        Vec3 from=shell.at,step=GunBallistics.segment(shell.velocity,shell.left),to=from.add(step);
        if(step.lengthSqr()<1e-4||!loaded(level,from)||!loaded(level,to))return;
        var block=level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,source));
        boolean ground=block.getType()!=HitResult.Type.MISS;
        if(ground)to=block.getLocation();
        Entity struck=null;
        double nearest=1;
        var path=new AABB(from,to).inflate(13);
        for(var e:near){
            if(!e.isAlive()||!path.intersects(e.getBoundingBox()))continue;
            double hit=rules.entry(e,from,to);
            if(hit<nearest){nearest=hit;struck=e;}
        }
        Vec3 point=from.lerp(to,nearest);
        float force=(float)Math.clamp(shell.velocity.length()/gun.speed,.25,1.25);
        if(struck!=null){
            JetParticles.trace(level,new Avionics.Trace(from,point,(shell.tracer?1:0)|2|16|(gun.explosive?32:0),gun.rgb,0,0));
            rules.damage(level,struck,point,shell.velocity,force,shell.owner);
            return;
        }
        double left=shell.left-from.distanceTo(point);
        if(!ground){
            if(shell.tracer)JetParticles.trace(level,new Avionics.Trace(from,point,1,gun.rgb,0,0));
            if(left>.01)shells.addLast(new Shell(to,GunBallistics.step(shell.velocity),left,shell.tracer,shell.skips,shell.owner));
            return;
        }
        BlockPos pos=block.getBlockPos();
        BlockState state=level.getBlockState(pos);
        if(state.is(BlockTags.LEAVES)&&left>2){
            // Leaves do not stop thirty millimetres.
            shells.addLast(new Shell(point.add(shell.velocity.normalize()),shell.velocity.scale(.93),left-1,shell.tracer,shell.skips,shell.owner));
            if(shell.tracer)JetParticles.trace(level,new Avionics.Trace(from,point,1,gun.rgb,0,0));
            return;
        }
        var surface=surface(level,pos,state);
        Direction face=block.getDirection();
        Vec3 normal=Vec3.atLowerCornerOf(face.getNormal());
        Vec3 out=shell.skips<Ricochet.MOST&&left>4?Ricochet.bounce(surface,shell.velocity,normal,level.random::nextDouble):null;
        int flags=(shell.tracer?1:0)|2|(out!=null?4:0)|(surface==Ricochet.Surface.WATER?8:0)|(gun.explosive&&out==null?32:0);
        JetParticles.trace(level,new Avionics.Trace(from,point,flags,gun.rgb,net.minecraft.world.level.block.Block.getId(state),face.get3DDataValue()));
        if(out!=null)shells.addLast(new Shell(point.add(normal.scale(.05)),out,Math.min(left,170),shell.tracer,shell.skips+1,shell.owner));
    }
    static Ricochet.Surface surface(ServerLevel level,BlockPos pos,BlockState state){
        if(!level.getFluidState(pos).isEmpty()&&state.getCollisionShape(level,pos).isEmpty())
            return level.getFluidState(pos).is(FluidTags.WATER)?Ricochet.Surface.WATER:Ricochet.Surface.SOFT;
        return surface(state.getSoundType(),state.is(BlockTags.MINEABLE_WITH_PICKAXE),state.is(BlockTags.SAND)||state.is(BlockTags.SNOW)||state.is(BlockTags.WOOL),state.is(BlockTags.MINEABLE_WITH_AXE));
    }
    static Ricochet.Surface surface(SoundType sound,boolean pickaxe,boolean soft,boolean axe){
        if(sound==SoundType.METAL||sound==SoundType.NETHERITE_BLOCK||sound==SoundType.ANVIL||sound==SoundType.COPPER||sound==SoundType.CHAIN)return Ricochet.Surface.METAL;
        if(sound==SoundType.GLASS)return Ricochet.Surface.GLASS;
        if(soft)return Ricochet.Surface.SOFT;
        return pickaxe?Ricochet.Surface.STONE:axe?Ricochet.Surface.WOOD:Ricochet.Surface.EARTH;
    }
}
