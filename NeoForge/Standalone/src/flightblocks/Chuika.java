package flightblocks;

import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import ru.player.cruisemissiles.entity.Mavic3TEntity;

@EventBusSubscriber(modid="flightblocks")
public final class Chuika extends Item {
    Chuika(){super(new Properties().stacksTo(1));}
    static boolean powered(ItemStack stack){
        return stack.getItem() instanceof Chuika && stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY)
            .copyTag().getBoolean("Screen");
    }
    static boolean blocked(ItemStack stack){
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBoolean("NoVideo");
    }
    static UUID link(ItemStack stack){
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return tag.hasUUID("Camera")?tag.getUUID("Camera"):null;
    }
    private static void power(Player p,ItemStack stack,boolean on,UUID camera){
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->{
            tag.putBoolean("Screen",on);
            if(!on){tag.remove("Camera");tag.remove("NoVideo");}
            if(camera!=null)tag.putUUID("Camera",camera);
        });
        p.level().playSound(null,p.blockPosition(),FlightBlocks.AUDIO.get("chuika_key").get(),SoundSource.PLAYERS,.42f,on?1f:.68f);
    }
    private static boolean bind(PlayerInteractEvent event,net.minecraft.world.entity.Entity target){
        var stack=event.getItemStack();
        if(!(stack.getItem() instanceof Chuika || stack.getItem() instanceof PilotMonitor) || !(target instanceof Mavic3TEntity drone)
                || !drone.isAlive() || event.getEntity().isSpectator())return false;
        if(event.getEntity() instanceof ServerPlayer player && player.canInteractWithEntity(drone,0)){
            if(stack.getItem() instanceof PilotMonitor){
                PilotMonitor.select(player,stack,drone);
                return true;
            }
            CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->{
                tag.putBoolean("NoVideo",DroneLink.optical(drone));
                tag.remove("Fiber");
                tag.remove("Camera");
            });
            boolean hidden=DroneLink.optical(drone);
            power(player,stack,true,hidden?null:drone.getUUID());
            player.displayClientMessage(hidden?Component.translatable("flightblocks.chuika.empty")
                :Component.translatable("flightblocks.chuika.bound",drone.getName()),true);
        }
        return true;
    }
    @SubscribeEvent public static void specific(PlayerInteractEvent.EntityInteractSpecific e){
        if(bind(e,e.getTarget())){
            e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
            e.setCanceled(true);
        }
    }
    @SubscribeEvent public static void entity(PlayerInteractEvent.EntityInteract e){
        if(bind(e,e.getTarget())){
            e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
            e.setCanceled(true);
        }
    }
    @Override public int getUseDuration(ItemStack stack,LivingEntity entity){return 72000;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        boolean off=player.isShiftKeyDown();
        if(!level.isClientSide && powered(stack)==off)power(player,stack,!off,null);
        if(!off)player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }
    @Override public void appendHoverText(ItemStack s,TooltipContext ctx,java.util.List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("flightblocks.chuika.raise").withStyle(net.minecraft.ChatFormatting.GRAY));
        lines.add(Component.translatable("flightblocks.chuika.help").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
