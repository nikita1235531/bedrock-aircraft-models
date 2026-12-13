package flightblocks;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid="flightblocks", value=Dist.CLIENT, bus=EventBusSubscriber.Bus.MOD)
public final class Client {
    @SubscribeEvent
    public static void keys(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) {
        event.register(FlightMap.KEY);
    }
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(FlightBlocks.MIG.get(), FlightRenderer::new);
        event.registerEntityRenderer(FlightBlocks.FLANKER.get(), FlightRenderer::new);
        event.registerEntityRenderer(FlightBlocks.FENCER.get(), FlightRenderer::new);
        event.registerEntityRenderer(FlightBlocks.STORM.get(), StormRenderer::new);
    }
}
