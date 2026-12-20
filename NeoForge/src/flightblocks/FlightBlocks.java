package flightblocks;

import com.atsuishio.superbwarfare.entity.vehicle.A10Entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

@Mod("flightblocks")
public final class FlightBlocks {
    private static final DeferredRegister<EntityType<?>> TYPES =
        DeferredRegister.create(Registries.ENTITY_TYPE, "flightblocks");

    static final Supplier<EntityType<A10Entity>> MIG = plane("mig_29");
    static final Supplier<EntityType<A10Entity>> MIG_UA = plane("mig_29_ua");
    static final Supplier<EntityType<A10Entity>> FENCER_UA = plane("su_24m_ua");
    static final Supplier<EntityType<A10Entity>> FLANKER = plane("su_33"), FLANKER_30 = plane("su_30"),
        FULLBACK = plane("su_34");
    static final Supplier<EntityType<A10Entity>> FENCER = plane("su_24m");
    static final Supplier<EntityType<StoreRelease>> RELEASE_27=release("r27"), RELEASE_73=release("r73"),
        RELEASE_60=release("r60"), RELEASE_77=release("r77");
    static final Supplier<EntityType<AmwInterceptor>> R27=flight("r27_amw"), R73=flight("r73_amw"),
        R60=flight("r60_amw"), R77=flight("r77_amw");

    static int kind(net.minecraft.world.entity.Entity e){
        var t=e.getType();
        if(t==R27.get() || t==RELEASE_27.get())return 1;
        if(t==R73.get() || t==RELEASE_73.get())return 2;
        if(t==R77.get() || t==RELEASE_77.get())return 5;
        if(t==R60.get() || t==RELEASE_60.get())return 6;
        return 3;
    }

    private static Supplier<EntityType<StoreRelease>> release(String id) {
        return TYPES.register(id, () -> EntityType.Builder.<StoreRelease>of(StoreRelease::new, MobCategory.MISC)
            .sized(.75f,.75f).noSave().updateInterval(1).build("flightblocks:"+id));
    }
    private static Supplier<EntityType<AmwInterceptor>> flight(String id) {
        return TYPES.register(id, () -> EntityType.Builder.<AmwInterceptor>of(AmwInterceptor::new, MobCategory.MISC)
            .sized(.75f,.75f).clientTrackingRange(16).updateInterval(1).build("flightblocks:"+id));
    }
    static final Supplier<EntityType<StormEntity>> STORM = TYPES.register("storm_shadow",
        () -> EntityType.Builder.<StormEntity>of(StormEntity::new, MobCategory.MISC)
            .sized(.5f,.5f).clientTrackingRange(16).updateInterval(1).build("flightblocks:storm_shadow"));

    private static Supplier<EntityType<A10Entity>> plane(String id) {
        return TYPES.register(id, () -> EntityType.Builder.<A10Entity>of(FlightPlane::new, MobCategory.MISC)
            .sized(4f,3.8f).clientTrackingRange(Math.clamp(Integer.getInteger("flightblocks.aircraftTrackingChunks",32), 4, 32)).updateInterval(1).build("flightblocks:"+id));
    }

    static final SoundEvent CRASH=SoundEvent.createVariableRangeEvent(
        ResourceLocation.fromNamespaceAndPath("flightblocks","aircraft_crash"));

    public FlightBlocks(IEventBus bus) {
        bus.addListener(FlightLink::network);
        Hangar.register(bus);
        DeferredRegister<SoundEvent> sounds = DeferredRegister.create(Registries.SOUND_EVENT, "flightblocks");
        for (String id : new String[]{"mig_29", "su_33", "su_24m"}) {
            for (String suffix : new String[]{"_engine", "_flyby", "_start", "_chime", "_pull_up", "_sink_rate", "_terrain", "_terrain_ahead", "_too_low_gear", "_too_low_terrain"}) {
                String key = id + suffix;
                sounds.register(key, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("flightblocks", key)));
            }
        }
        for(String key : new String[]{"su_33_lock", "su_33_incoming", "sonic_boom", "airflow"})
            sounds.register(key, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("flightblocks",key)));
        sounds.register("aircraft_crash",()->CRASH);
        sounds.register(bus);
        TYPES.register(bus);
    }
}
