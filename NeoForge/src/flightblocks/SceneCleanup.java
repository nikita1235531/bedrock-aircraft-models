package flightblocks;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Bound the lifetime of Flight Blocks objects, including across chunk unloads. */
@EventBusSubscriber(modid="flightblocks")
public final class SceneCleanup {
    private static final String BORN="flightblocks_scene_born";
    @SubscribeEvent
    public static void expire(EntityTickEvent.Pre event){
        var e=event.getEntity();
        if(e.level().isClientSide || e.isRemoved())return;
        if(!(e instanceof StormEntity || e instanceof AmwAnimation || e.hasCustomName() ||
            e.getUUID().getMostSignificantBits()>>>32==0x46425353L))return;
        String marker=StormEntity.marker(e);
        if(!(e instanceof StormEntity) && marker==null)return;
        long now=e.level().getGameTime();
        var data=e.getPersistentData();
        if(!data.contains(BORN))data.putLong(BORN,SceneTime.start(marker,now,now-e.tickCount+1));
        long born=data.getLong(BORN);
        if(born>now)data.putLong(BORN,now);
        else if(SceneTime.expired(now,born)){
            e.discard();
            event.setCanceled(true);
        }
    }
}
