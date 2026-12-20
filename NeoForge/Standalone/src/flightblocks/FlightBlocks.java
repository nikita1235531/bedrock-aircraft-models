package flightblocks;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.*;

@Mod("flightblocks")
public final class FlightBlocks {
    static final String[] IDS={"mig_29","mig_29_ua","su_24m","su_24m_ua","su_30","su_33","su_34"};
    static final String[] NAMES={"MiG-29","MiG-29 UA","Su-24M","Su-24M UA","Su-30SM","Su-33","Su-34"};
    static ResourceLocation id(String key){return ResourceLocation.fromNamespaceAndPath("flightblocks",key);}
    static final List<DeferredHolder<EntityType<?>,EntityType<Jet>>> types=new ArrayList<>();
    public FlightBlocks(IEventBus bus){
        var entities=DeferredRegister.create(Registries.ENTITY_TYPE,"flightblocks");
        var items=DeferredRegister.createItems("flightblocks");
        for(int i=0;i<IDS.length;i++){
            int variant=i;
            String name=IDS[i];
            var type=entities.register(name,()->EntityType.Builder.<Jet>of((t,l)->new Jet(t,l,variant),MobCategory.MISC)
                .sized(4,3.8f).clientTrackingRange(32).updateInterval(1).build(id(name).toString()));
            types.add(type);
            items.register(name,()->new Item(new Item.Properties().stacksTo(1)){
                @Override public InteractionResult useOn(UseOnContext c){
                    var level=c.getLevel();
                    if(!level.isClientSide){
                        var jet=type.get().create(level);
                        var p=c.getClickedPos().relative(c.getClickedFace());
                        if(jet==null)return InteractionResult.FAIL;
                        jet.moveTo(p.getX()+.5,p.getY()+.01,p.getZ()+.5,c.getRotation(),0);
                        jet.flight.orient(c.getRotation(),0,0);
                        if(!level.noCollision(jet)||!level.addFreshEntity(jet))return InteractionResult.FAIL;
                        if(c.getPlayer()==null||!c.getPlayer().isCreative())c.getItemInHand().shrink(1);
                    }
                    return InteractionResult.sidedSuccess(level.isClientSide);
                }
            });
        }
        entities.register(bus);
        items.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey().location().toString().equals("minecraft:tools_and_utilities"))
                items.getEntries().forEach(item->e.accept(item.get()));
        });
        bus.addListener((RegisterPayloadHandlersEvent e)->e.registrar("flight2").playToServer(
            Input.TYPE,Input.CODEC,(p,ctx)->{
                if(ctx.player().getVehicle() instanceof Jet jet && jet.getFirstPassenger()==ctx.player())
                    jet.control(p);
            }));
    }
    record Input(byte x,byte y,byte buttons) implements CustomPacketPayload{
        static final Type<Input> TYPE=new Type<>(id("stick"));
        static final StreamCodec<RegistryFriendlyByteBuf,Input> CODEC=StreamCodec.of(
            (buf,v)->buf.writeByte(v.x).writeByte(v.y).writeByte(v.buttons),
            b->new Input(b.readByte(),b.readByte(),b.readByte()));
        public Type<Input> type(){return TYPE;}
    }
}
