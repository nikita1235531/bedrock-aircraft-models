package flightblocks;

import java.util.function.Supplier;
import com.atsuishio.superbwarfare.entity.vehicle.A10Entity;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Hangar {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,"flightblocks");
    private static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,"flightblocks");
    static java.util.List<String> stores(String plane){
        return switch(plane){
            case "mig_29","mig_29_ua" -> java.util.List.of("r27","r60");
            case "su_24m","su_24m_ua" -> java.util.List.of("storm_shadow","r27","r60");
            default -> java.util.List.of("r27","r73","r77");
        };
    }
    static void register(IEventBus bus){
        var mig=ITEMS.register("mig_29",()->new Aircraft(FlightBlocks.MIG));
        var migUa=ITEMS.register("mig_29_ua",()->new Aircraft(FlightBlocks.MIG_UA));
        var su24Ua=ITEMS.register("su_24m_ua",()->new Aircraft(FlightBlocks.FENCER_UA));
        var su34=ITEMS.register("su_34",()->new Aircraft(FlightBlocks.FULLBACK));
        var su30=ITEMS.register("su_30",()->new Aircraft(FlightBlocks.FLANKER_30));
        var r60=ITEMS.register("r60",()->new Item(new Item.Properties()));
        var r77=ITEMS.register("r77",()->new Item(new Item.Properties()));
        var su33=ITEMS.register("su_33",()->new Aircraft(FlightBlocks.FLANKER));
        var su24=ITEMS.register("su_24m",()->new Aircraft(FlightBlocks.FENCER));
        var r27=ITEMS.register("r27",()->new Item(new Item.Properties()));
        var r73=ITEMS.register("r73",()->new Item(new Item.Properties()));
        var storm=ITEMS.register("storm_shadow",()->new Item(new Item.Properties()));
        TABS.register("hangar",()->CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.flightblocks"))
            .icon(()->new ItemStack(su33.get()))
            .displayItems((ctx,out)->{
                out.accept(mig.get());out.accept(migUa.get());out.accept(su33.get());out.accept(su30.get());out.accept(su34.get());
                out.accept(su24.get());out.accept(su24Ua.get());
                out.accept(r27.get());out.accept(r73.get());out.accept(storm.get());out.accept(r60.get());out.accept(r77.get());
            }).build());
        ITEMS.register(bus);
        TABS.register(bus);
    }
    private static final class Aircraft extends Item {
        final Supplier<EntityType<A10Entity>> type;
        Aircraft(Supplier<EntityType<A10Entity>> type){super(new Properties().stacksTo(1));this.type=type;}
        @Override public InteractionResult useOn(UseOnContext ctx){
            var level=ctx.getLevel();
            var player=ctx.getPlayer();
            if(player==null || ctx.getClickedFace()!=Direction.UP)return InteractionResult.PASS;
            if(level.isClientSide)return InteractionResult.SUCCESS;
            var plane=type.get().create(level);
            if(plane==null)return InteractionResult.FAIL;
            var at=ctx.getClickedPos().above();
            plane.moveTo(at.getX()+.5,at.getY()+.05,at.getZ()+.5,player.getYRot(),0);
            if(!level.getWorldBorder().isWithinBounds(at) || !level.noCollision(plane,plane.getBoundingBox())
                || !level.addFreshEntity(plane))return InteractionResult.FAIL;
            if(!player.isCreative())ctx.getItemInHand().shrink(1);
            return InteractionResult.CONSUME;
        }
    }
}
