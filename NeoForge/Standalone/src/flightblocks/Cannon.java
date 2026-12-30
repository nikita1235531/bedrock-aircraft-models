package flightblocks;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The gun of an aircraft: rate of fire, heat, and who can be hit. The shells fly in {@link Shells}. */
final class Cannon implements Shells.Rules {
    private final Jet source;
    final GunBallistics barrel=new GunBallistics();
    private final Shells shells;
    private int trigger;
    private float feed;
    Cannon(Jet source){this.source=source;shells=new Shells(Shells.Gun.of(source.variant));}
    static int capacity(int variant){return variant==FlightBlocks.F16C?511:variant==FlightBlocks.F22?480:variant==FlightBlocks.RAFALE?125:150;}

    static Vec3 muzzle(int variant){
        // Position just ahead of the skin on each current mesh, in model space.
        return switch(variant){
            case 0,1 -> new Vec3(-.80,2.24,-3.90);
            case 2,3 -> new Vec3(.525,1.46,-4.44);
            case 4,5 -> new Vec3(.75,2.62,-5.25);
            case 6 -> new Vec3(1.18,2.8,-3.20);
            case FlightBlocks.RAFALE -> new Vec3(.97,2.16,-3.52);
            case FlightBlocks.F16C -> new Vec3(-.80,2.22,-2.60);
            case FlightBlocks.F22 -> new Vec3(.89,2.32,-4.14);
            default -> throw new IllegalArgumentException("Aircraft "+variant);
        };
    }
    private boolean ready(ServerPlayer pilot){
        var s=source.systems;
        return s.rounds>0&&s.fold<=.01f&&!s.blackout()&&source.getFirstPassenger()==pilot;
    }
    /** The trigger is held: the gun runs on until the order stops coming. */
    static void fire(Jet source,ServerPlayer pilot){
        if(source.systems.cannon.ready(pilot))source.systems.cannon.trigger=3;
    }
    void tick(){
        barrel.tick();
        var level=(ServerLevel)source.level();
        if(trigger>0&&source.getFirstPassenger() instanceof ServerPlayer pilot&&ready(pilot)){
            trigger--;
            var gun=Shells.Gun.of(source.variant);
            feed+=gun.rate;
            barrel.shot();
            while(feed>=1&&source.systems.rounds>0){feed--;shoot(level,gun,pilot);}
            level.broadcastEntityEvent(source,Jet.GUN_SOUND);
        }else{trigger=0;feed=0;}
        shells.tick(level,source,this);
    }
    private void shoot(ServerLevel level,Shells.Gun gun,ServerPlayer pilot){
        var rotation=Jet.attitude(source.getYRot(),source.getXRot(),source.roll);
        var muzzle=source.position().add(Jet.transform(muzzle(source.variant),rotation));
        double radius=barrel.spread()*Math.sqrt(level.random.nextDouble()),angle=level.random.nextDouble()*2*Math.PI;
        var direction=rotation.transform(new org.joml.Vector3f((float)(radius*Math.cos(angle)),(float)(radius*Math.sin(angle)),-1));
        var v=source.flight.velocity;
        Vec3 velocity=GunBallistics.velocity(new Vec3(direction.x,direction.y,direction.z),new Vec3(v.x,v.y,v.z),gun.speed);
        // Shells of one tick leave one after the other, not side by side.
        shells.add(muzzle.add(velocity.scale(level.random.nextDouble()*.5)),velocity,GunBallistics.RANGE,pilot.getUUID());
        source.systems.rounds--;
    }
    @Override public boolean eligible(Entity other){
        if(!other.isAlive()||other.isSpectator()||other.getRootVehicle()==source)return false;
        if(other instanceof Jet||other instanceof Vehicle||other instanceof Drone||other instanceof Missile m&&!Missile.own(m,source)||other instanceof Kab500&&!Missile.own(other,source))return true;
        return other instanceof LivingEntity&&!(other.getVehicle() instanceof Jet)&&other.isPickable();
    }
    @Override public double entry(Entity e,Vec3 from,Vec3 to){return Autocannon.contact(e,from,to,.35);}
    @Override public void damage(ServerLevel level,Entity e,Vec3 point,Vec3 velocity,float force,java.util.UUID owner){
        if(!(level.getPlayerByUUID(owner) instanceof ServerPlayer pilot))return;
        var gun=Shells.Gun.of(source.variant);
        if(!Autocannon.strike(level,e,point,velocity,gun.jet*force,gun.other*force,pilot))return;
        source.systems.gunHit=5;
    }
}
