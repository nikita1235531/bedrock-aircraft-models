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
    static final int RAFALE=7, F16C=8, F22=9;
    static final String PROTOCOL="flightblocks160";
    static final String[] IDS={"mig_29","mig_29_ua","su_24m","su_24m_ua","su_30","su_33","su_34","rafale_c","f16c","f22"};
    static final String[] NAMES={"MiG-29","MiG-29 UA","Su-24M","Su-24M UA","Su-30SM","Su-33","Su-34","Rafale C","F-16C","F-22 Raptor"};
    static ResourceLocation id(String key){return ResourceLocation.fromNamespaceAndPath("flightblocks",key);}
    static final List<DeferredHolder<EntityType<?>,EntityType<Jet>>> types=new ArrayList<>();
    static final java.util.Map<Weapon,DeferredHolder<EntityType<?>,EntityType<Missile>>> MISSILES=new java.util.EnumMap<>(Weapon.class);
    static final java.util.Map<String,java.util.function.Supplier<net.minecraft.sounds.SoundEvent>> AUDIO=new java.util.HashMap<>();
    static DeferredHolder<EntityType<?>,EntityType<Kab500>> BOMB;
    static DeferredHolder<EntityType<?>,EntityType<Parachute>> PARACHUTE;
    static DeferredHolder<EntityType<?>,EntityType<StoreCart>> CART;
    static java.util.function.Supplier<Item> CART_ITEM;
    public FlightBlocks(IEventBus bus){
        var entities=DeferredRegister.create(Registries.ENTITY_TYPE,"flightblocks");
        var items=DeferredRegister.createItems("flightblocks");
        CART=entities.register("store_cart",()->EntityType.Builder.<StoreCart>of(StoreCart::new,MobCategory.MISC)
            .sized(1.55f,1f).clientTrackingRange(10).updateInterval(1).build(id("store_cart").toString()));
        var blocks=DeferredRegister.create(Registries.BLOCK,"flightblocks");
        var decor=blocks.register("store_cart",()->new CartBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
            .strength(1.2f).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion()));
        var mast=blocks.register("ew_mast",()->EwDecor.create(false));
        var panel=blocks.register("ew_panel",()->EwDecor.create(true));
        var mastItem=items.register("ew_mast",()->new BlockItem(mast.get(),new Item.Properties()));
        var panelItem=items.register("ew_panel",()->new BlockItem(panel.get(),new Item.Properties()));
        var station=blocks.register("ew_station",EwStation::create);
        var stationItem=items.register("ew_station",()->new BlockItem(station.get(),new Item.Properties()));
        Fleet.register(entities,items,bus);
        var spool=items.register("fiber_spool",()->new Item(new Item.Properties()));
        var pilotMonitor=items.register("pilot_monitor",PilotMonitor::new);
        var receiver=items.register("chuika",Chuika::new);
        blocks.register(bus);
        CART_ITEM=items.register("store_cart",()->new BlockItem(decor.get(),new Item.Properties()));
        BOMB=entities.register("kab500",()->EntityType.Builder.<Kab500>of(Kab500::new,MobCategory.MISC)
            .sized(.4f,.4f).clientTrackingRange(32).updateInterval(1).build(id("kab500").toString()));
        PARACHUTE=entities.register("parachute",()->EntityType.Builder.<Parachute>of(Parachute::new,MobCategory.MISC)
            .sized(.65f,1.85f).clientTrackingRange(12).updateInterval(1).build(id("parachute").toString()));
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
                        if(variant==F16C&&c.getPlayer()!=null&&c.getPlayer().isCreative()){
                            jet.systems.refill();
                            jet.syncSystems();
                        }
                        if(!level.noCollision(jet)||!level.addFreshEntity(jet))return InteractionResult.FAIL;
                        if(c.getPlayer()==null||!c.getPlayer().isCreative())c.getItemInHand().shrink(1);
                    }
                    return InteractionResult.sidedSuccess(level.isClientSide);
                }
            });
        }
        for(Weapon w:Weapon.values()){
            if(w!=Weapon.KAB500)MISSILES.put(w,entities.register(w.id,()->EntityType.Builder.<Missile>of((type,l)->new Missile(type,l,w),MobCategory.MISC)
                .sized(.75f,.75f).clientTrackingRange(32).updateInterval(1).build(id(w.id).toString())));
            items.register(w.id,()->w==Weapon.KAB500?new Item(new Item.Properties()):new MissileItem());
        }
        var audio=DeferredRegister.create(Registries.SOUND_EVENT,"flightblocks");
        for(String k:"su_30_start su_30_engine su_30_flyby su_34_start su_34_engine su_34_flyby f16c_start f16c_engine f16c_flyby f22_start f22_engine f22_flyby gear_servo gear_latch brake_servo us_attack us_decoy us_engine us_fuel us_g_limit us_hot us_pull_up us_sink_rate us_threat us_too_low_gear rafale_attack rafale_decoy rafale_engine rafale_fuel rafale_g_limit rafale_hot rafale_pull_up rafale_sink_rate rafale_threat rafale_too_low_gear strain_air strain_hull rafale_c_start rafale_c_engine rafale_c_flyby mig_29_engine mig_29_start su_33_engine su_33_start su_24m_engine su_24m_start mig_29_too_low_terrain mig_29_too_low_gear mig_29_terrain mig_29_terrain_ahead mig_29_sink_rate mig_29_pull_up su_33_too_low_terrain su_33_too_low_gear su_33_terrain su_33_terrain_ahead su_33_sink_rate su_33_pull_up su_24m_too_low_terrain su_24m_too_low_gear su_24m_terrain su_24m_terrain_ahead su_24m_sink_rate su_24m_pull_up mig_29_chime su_33_chime su_24m_chime su_33_incoming su_33_lock mig_29_flyby su_33_flyby su_24m_flyby sonic_boom airflow aircraft_crash flare_burst jet_roar radio_decoy radio_g_limit radio_attack radio_threat seeker_lock seeker_scan store_away threat_beep".split(" "))
            AUDIO.put(k,audio.register(k,()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id(k))));
        for(String k:List.of(
                "intake","burner","engine_fault","burner_on","burner_off","throttle_down",
                "spool_stop","vulcan_up","vulcan_down","blast_far","gsh","vulcan",
                "giat","gsh_far","vulcan_far","giat_far","ru_attack","ru_threat",
                "ru_decoy","ru_g_limit","ru_engine","ru_hot","ru_fuel","ru_pull_up",
                "ru_sink_rate","ru_too_low_gear","ua_attack","ua_threat","ua_decoy","ua_g_limit",
                "ua_engine","ua_hot","ua_fuel","ua_pull_up","ua_sink_rate","ua_too_low_gear"))
            AUDIO.put(k,audio.register(k,()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id(k))));
        for(String profile:List.of("mig_29","f16c","f22","rafale_c"))
            for(String suffix:List.of("intake","exhaust","hot","stop","cab_idle","cab_max","cab_hot","cab_start","cab_stop")){
                String key=profile+"_"+suffix;
                AUDIO.put(key,audio.register(key,()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id(key))));
            }
        for(String key:List.of("gun_cabin","vulcan_cabin","gsh_attack","gsh_release","giat_attack","giat_release","vulcan_attack","vulcan_release"))
            AUDIO.put(key,audio.register(key,()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id(key))));
        for(String key:List.of("us_speed","ru_speed"))
            AUDIO.put(key,audio.register(key,()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id(key))));
        for(String k:List.of("ew_power","chuika_key","drone_motor","rotor_motor","track_motor"))
            AUDIO.put(k,audio.register(k,()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id(k))));
        FleetAudio.register(k->AUDIO.put(k,audio.register(k,()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id(k)))));
        audio.register(bus);
        var tabs=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,"flightblocks");
        var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
        tabs.register("aircraft",()->CreativeModeTab.builder()
            .title(net.minecraft.network.chat.Component.translatable("flightblocks.ui.hangar"))
            .icon(()->new ItemStack(registry.get(id(IDS[F22]))))
            .displayItems((p,out)->{
                for(String name:IDS)out.accept(registry.get(id(name)));
                out.accept(CART_ITEM.get());
                out.accept(mastItem.get());
                out.accept(panelItem.get());
                out.accept(stationItem.get());
                out.accept(receiver.get());
                out.accept(pilotMonitor.get());
                out.accept(spool.get());
                Fleet.items.forEach(item->out.accept(item.get()));
            }).build());
        tabs.register("ordnance",()->CreativeModeTab.builder()
            .title(net.minecraft.network.chat.Component.translatable("flightblocks.ui.ordnance"))
            .icon(()->new ItemStack(registry.get(Weapon.R73.itemId())))
            .displayItems((p,out)->{
                for(var mode:Weapon.Mode.values())for(var w:Weapon.values())
                    if(w.mode==mode&&w!=Weapon.RAVEN&&w!=Weapon.KAB500)out.accept(registry.get(w.itemId()));
            }).build());
        tabs.register(bus);
        bus.addListener(Avionics::network);
        bus.addListener(FlightLink::network);
        entities.register(bus);
        items.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey().location().toString().equals("minecraft:tools_and_utilities"))
                items.getEntries().stream().filter(item->!item.getId().equals(Weapon.RAVEN.itemId())&&!item.getId().equals(Weapon.KAB500.itemId())).forEach(item->e.accept(item.get()));
        });
        bus.addListener((RegisterPayloadHandlersEvent e)->e.registrar(FlightBlocks.PROTOCOL).playToServer(
            Fiber.Cut.TYPE,StreamCodec.unit(new Fiber.Cut()),(msg,ctx)->Fiber.cut(ctx.player())).playToServer(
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
