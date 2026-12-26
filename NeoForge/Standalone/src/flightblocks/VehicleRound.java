package flightblocks;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

final class VehicleRound extends ThrowableItemProjectile {
    VehicleRound(EntityType<? extends VehicleRound> type,Level level){super(type,level);}
    static boolean launch(ServerLevel level,Vec3 start,Vec3 end,Vehicle source,Player pilot){
        var round=Fleet.round.get().create(level);
        if(round==null)return false;
        round.setOwner(pilot==null?source:pilot);
        round.setPos(start);
        round.setNoGravity(true);
        var delta=end.subtract(start);
        round.shoot(delta.x,delta.y,delta.z,3,0);
        return level.addFreshEntity(round);
    }
    @Override protected Item getDefaultItem(){return BuiltInRegistries.ITEM.get(FlightBlocks.id("vehicle_round"));}
    @Override public void tick(){
        super.tick();
        if(level().isClientSide)level().addParticle(ParticleTypes.CLOUD,getX(),getY(),getZ(),0,.01,0);
        else if(tickCount>70)discard();
    }
    @Override protected void onHit(HitResult hit){
        if(!(level() instanceof ServerLevel world)||isRemoved())return;
        if(hit instanceof EntityHitResult contact){
            var e=contact.getEntity();
            if(e!=getOwner()&&(getOwner()==null||!getOwner().isAlliedTo(e)))
                e.hurt(damageSources().thrown(this,getOwner()),20);
        }
        AircraftBlast.show(world,hit.getLocation(),2,true);
        playSound(net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),1,1);
        discard();
    }
}
