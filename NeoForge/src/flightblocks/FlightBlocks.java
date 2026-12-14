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
    static final Supplier<EntityType<A10Entity>> FLANKER = plane("su_33");
    static final Supplier<EntityType<A10Entity>> FENCER = plane("su_24m");
    static final Supplier<EntityType<com.atsuishio.superbwarfare.entity.projectile.Agm65Entity>> R27=gameType("r27"), R73=gameType("r73");
    private static Supplier<EntityType<com.atsuishio.superbwarfare.entity.projectile.Agm65Entity>> gameType(String id){
        return TYPES.register(id,()->EntityType.Builder.<com.atsuishio.superbwarfare.entity.projectile.Agm65Entity>of(
            com.atsuishio.superbwarfare.entity.projectile.Agm65Entity::new,MobCategory.MISC)
            .sized(.75f,.75f).clientTrackingRange(16).updateInterval(1).build("flightblocks:"+id));
    }
    static final Supplier<EntityType<StormEntity>> STORM = TYPES.register("storm_shadow",
        () -> EntityType.Builder.<StormEntity>of(StormEntity::new, MobCategory.MISC)
            .sized(.5f,.5f).clientTrackingRange(16).updateInterval(1).build("flightblocks:storm_shadow"));

    private static Supplier<EntityType<A10Entity>> plane(String id) {
        return TYPES.register(id, () -> EntityType.Builder.<A10Entity>of(FlightPlane::new, MobCategory.MISC)
            .sized(4f,3.8f).clientTrackingRange(16).updateInterval(1).build("flightblocks:"+id));
    }

    public FlightBlocks(IEventBus bus) {
        bus.addListener(FlightLink::network);
        Hangar.register(bus);
        DeferredRegister<SoundEvent> sounds = DeferredRegister.create(Registries.SOUND_EVENT, "flightblocks");
        for (String id : new String[]{"mig_29", "su_33", "su_24m"}) {
            for (String suffix : new String[]{"_engine", "_start", "_chime", "_pull_up", "_sink_rate", "_terrain", "_terrain_ahead", "_too_low_gear", "_too_low_terrain"}) {
                String key = id + suffix;
                sounds.register(key, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("flightblocks", key)));
            }
        }
        for (String key : new String[]{"airflow","gear_travel","hood_open","hood_close","touchdown"})
            sounds.register(key, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("flightblocks",key)));
        sounds.register(bus);
        TYPES.register(bus);
    }
}
