package flightblocks;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import java.util.UUID;
final class PilotMonitor extends Item {
    PilotMonitor(){super(new Properties().stacksTo(1));}

    static UUID bound(ItemStack stack){
        if(!(stack.getItem() instanceof PilotMonitor))return null;
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return tag.hasUUID("PilotDrone")?tag.getUUID("PilotDrone"):tag.hasUUID("LancetUuid")?tag.getUUID("LancetUuid"):null;
    }
    static boolean holds(Player p,Drone d){
        return d.getUUID().equals(bound(p.getMainHandItem()))||d.getUUID().equals(bound(p.getOffhandItem()));
    }
    static void select(ServerPlayer player,ItemStack stack,Drone drone){
        if(drone.trainingBot()){
            player.displayClientMessage(Component.translatable("flightblocks.monitor.invalid"),true);
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putUUID("PilotDrone",drone.getUUID()));
        var mode=Component.translatable(DroneLink.optical(drone)?"flightblocks.link.optical":"flightblocks.link.radio");
        player.displayClientMessage(Component.translatable("flightblocks.monitor.selected",mode),true);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        if(player.isSpectator())return InteractionResultHolder.fail(stack);
        if(bound(stack)==null){
            if(!level.isClientSide)player.displayClientMessage(Component.translatable("flightblocks.monitor.help"),true);
            return InteractionResultHolder.consume(stack);
        }
        if(level instanceof net.minecraft.server.level.ServerLevel world && player instanceof ServerPlayer p){
            if(!(world.getEntity(bound(stack)) instanceof Drone d)||!d.open(p))
                p.displayClientMessage(Component.translatable("flightblocks.monitor.unavailable"),true);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("flightblocks.monitor.help").withStyle(ChatFormatting.GRAY));
        if(bound(s)!=null)
            lines.add(Component.translatable("flightblocks.monitor.ready").withStyle(ChatFormatting.AQUA));
    }
}
