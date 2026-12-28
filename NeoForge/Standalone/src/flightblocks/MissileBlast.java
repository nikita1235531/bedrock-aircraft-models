package flightblocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.network.PacketDistributor;

/** Warhead effects of Flight Blocks stores. Damage on the server, one packet for the picture and the sound. */
final class MissileBlast {
    static final byte GROUND=0,AIR=1,INTERCEPT=2,WATER=3;
    static final double RANGE=1024;

    static void ground(ServerLevel world,Entity round,Vec3 hit,Vec3 path,float power,double penetration,ServerPlayer pilot){
        Vec3 dir=path.lengthSqr()<1e-6?new Vec3(0,-1,0):path.normalize();
        boolean water=!world.getFluidState(BlockPos.containing(hit.add(dir.scale(.2)))).isEmpty();
        Vec3 center=hit.subtract(dir.scale(.35));
        // A penetrating warhead goes off inside the structure, but never behind it.
        if(!water)for(double depth=.5;depth<=penetration;depth+=.5){
            Vec3 inside=hit.add(dir.scale(depth));
            var at=BlockPos.containing(inside);
            if(world.isOutsideBuildHeight(at)||world.getBlockState(at).getCollisionShape(world,at).isEmpty())break;
            center=inside;
        }
        explode(world,round,center,power,true,world.damageSources().explosion(round,pilot));
        show(world,hit,power,water?WATER:GROUND,dir);
    }

    /** Damage without the picture and the sound of a vanilla explosion. */
    static void explode(ServerLevel world,Entity round,Vec3 at,float power,boolean terrain,net.minecraft.world.damagesource.DamageSource source){
        // The same rule as for TNT decides whether broken blocks drop.
        var mode=!terrain?Explosion.BlockInteraction.KEEP:world.getGameRules().getBoolean(GameRules.RULE_TNT_EXPLOSION_DROP_DECAY)?Explosion.BlockInteraction.DESTROY_WITH_DECAY:Explosion.BlockInteraction.DESTROY;
        var blast=new Explosion(world,round,source,null,at.x,at.y,at.z,power,false,mode,
            ParticleTypes.EXPLOSION,ParticleTypes.EXPLOSION_EMITTER,SoundEvents.GENERIC_EXPLODE);
        if(EventHooks.onExplosionStart(world,blast))return;
        blast.explode();
        blast.finalizeExplosion(false);
        blast.getHitPlayers().forEach((player,push)->{
            if(player instanceof ServerPlayer p)p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(
                p.getId(),p.getDeltaMovement().add(push)));
        });
    }

    static void show(ServerLevel world,Vec3 at,float power,byte kind,Vec3 path){
        PacketDistributor.sendToPlayersNear(world,null,at.x,at.y,at.z,RANGE,
            new FlightLink.Burst(at,power,kind,path.lengthSqr()<1e-6?Vec3.ZERO:path.normalize()));
    }
}
