package flightblocks;

import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid="flightblocks")
public final class MissileItem extends Item {
    MissileItem(){super(new Properties());}

    static boolean restricted(Player p){
        if(p.isCreative()||p.isSpectator()||p.isPassenger())return false;
        var inventory=p.getInventory();
        for(int i=0;i<inventory.getContainerSize();i++)
            if(inventory.getItem(i).getItem() instanceof MissileItem)return true;
        return false;
    }

    private static final AttributeModifier WEIGHT=new AttributeModifier(FlightBlocks.id("missile_weight"),
        -1,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    @SubscribeEvent public static void tick(PlayerTickEvent.Pre event){
        var player=event.getEntity();
        if(player.level().isClientSide)return;
        var speed=player.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed==null)return;
        boolean blocked=restricted(player);
        if(blocked&&!speed.hasModifier(WEIGHT.id()))speed.addTransientModifier(WEIGHT);
        else if(!blocked&&speed.hasModifier(WEIGHT.id()))speed.removeModifier(WEIGHT.id());
    }
}
