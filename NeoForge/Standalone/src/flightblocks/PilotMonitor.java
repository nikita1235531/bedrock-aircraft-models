package flightblocks;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import ru.player.cruisemissiles.entity.Mavic3TEntity;
import ru.player.cruisemissiles.lancet.LancetCameraItem;
import ru.player.cruisemissiles.registry.ModItems;

/** Uses the stock AMW camera binding and operator checks. No receiver data is shared. */
final class PilotMonitor extends Item {
    PilotMonitor(){super(new Properties().stacksTo(1));}

    static void select(ServerPlayer player,ItemStack stack,Mavic3TEntity drone){
        if(!drone.isKvn()||drone.trainingBot()){
            player.displayClientMessage(Component.translatable("flightblocks.monitor.invalid"),true);
            return;
        }
        LancetCameraItem.bindMavic(stack,drone);
        var mode=Component.translatable(DroneLink.optical(drone)?"flightblocks.link.optical":"flightblocks.link.radio");
        player.displayClientMessage(Component.translatable("flightblocks.monitor.selected",mode),true);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        if(player.isSpectator())return InteractionResultHolder.fail(stack);
        if(LancetCameraItem.boundUuid(stack)==null||LancetCameraItem.boundKind(stack)!=LancetCameraItem.KIND_KVN){
            if(!level.isClientSide)player.displayClientMessage(Component.translatable("flightblocks.monitor.help"),true);
            return InteractionResultHolder.consume(stack);
        }
        return ModItems.LANCET_CAMERA.get().use(level,player,hand);
    }

    @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("flightblocks.monitor.help").withStyle(ChatFormatting.GRAY));
        if(LancetCameraItem.boundUuid(s)!=null)
            lines.add(Component.translatable("flightblocks.monitor.ready").withStyle(ChatFormatting.AQUA));
    }
}
