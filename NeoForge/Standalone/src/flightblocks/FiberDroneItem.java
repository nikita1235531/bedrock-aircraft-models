package flightblocks;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import ru.player.cruisemissiles.item.VehicleItemPlacement;
import ru.player.cruisemissiles.registry.ModEntities;

final class FiberDroneItem extends Item {
    FiberDroneItem(){super(new Properties().stacksTo(1));}
    @Override public InteractionResult useOn(UseOnContext ctx){
        var level=ctx.getLevel();
        var p=ctx.getPlayer();
        if(p==null||p.isSpectator())return InteractionResult.FAIL;
        if(level.isClientSide)return InteractionResult.SUCCESS;
        var d=ModEntities.KVN.get().create(level);
        if(d==null)return InteractionResult.FAIL;
        var pos=ctx.getClickedPos();
        d.moveTo(pos.getX()+.5,pos.getY()+1.05,pos.getZ()+.5,p.getYRot(),0);
        VehicleItemPlacement.moveBeyondPlayer(d,p);
        DroneLink.of(d).flightblocks$wire(p.blockPosition(),false);
        if(!level.noCollision(d)||!level.addFreshEntity(d))return InteractionResult.FAIL;
        ctx.getItemInHand().consume(1,p);
        return InteractionResult.CONSUME;
    }
}
