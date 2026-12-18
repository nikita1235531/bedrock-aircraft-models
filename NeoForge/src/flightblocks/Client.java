package flightblocks;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid="flightblocks", value=Dist.CLIENT, bus=EventBusSubscriber.Bus.MOD)
public final class Client {
    @SubscribeEvent
    public static void keys(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) {
        event.register(PlaneView.SHOT);
        event.register(FlightMap.KEY);
        event.register(FlightMap.RELEASE);
        event.register(Cockpit.CONSOLE);
        event.register(Cockpit.RACKS);
        event.register(Cockpit.ZOOM);
        event.register(Cockpit.CYCLE);
        event.register(Cockpit.EXPAND);
        event.register(Cockpit.NORTH);
        event.register(Cockpit.CONTROLS);
        event.register(FlightMap.FOLD);
        event.register(FlightMap.HANGAR);
        event.register(FlightMap.COBRA);
        event.register(FlightMap.KULBIT);
        event.register(FlightMap.REVERSAL);
    }
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        StoreRenderer.invalidate();
        event.registerEntityRenderer(FlightBlocks.MIG_UA.get(), FlightRenderer::new);
        event.registerEntityRenderer(FlightBlocks.FENCER_UA.get(), FlightRenderer::new);
        event.registerEntityRenderer(FlightBlocks.MIG.get(), FlightRenderer::new);
        event.registerEntityRenderer(FlightBlocks.FLANKER.get(), FlightRenderer::new);
        event.registerEntityRenderer(FlightBlocks.FULLBACK.get(), FlightRenderer::new);
        event.registerEntityRenderer(FlightBlocks.FLANKER_30.get(), FlightRenderer::new);
        event.registerEntityRenderer(FlightBlocks.RELEASE_60.get(),ctx->new StoreRenderer<>(ctx,"r60"));
        event.registerEntityRenderer(FlightBlocks.RELEASE_77.get(),ctx->new StoreRenderer<>(ctx,"r77"));
        event.registerEntityRenderer(FlightBlocks.R60.get(),ctx->new StoreRenderer<>(ctx,"r60"));
        event.registerEntityRenderer(FlightBlocks.R77.get(),ctx->new StoreRenderer<>(ctx,"r77"));
        event.registerEntityRenderer(FlightBlocks.FENCER.get(), FlightRenderer::new);
        event.registerEntityRenderer(FlightBlocks.RELEASE_27.get(),ctx->new StoreRenderer<>(ctx,"r27"));
        event.registerEntityRenderer(FlightBlocks.RELEASE_73.get(),ctx->new StoreRenderer<>(ctx,"r73"));
        event.registerEntityRenderer(FlightBlocks.R27.get(),ctx->new StoreRenderer<>(ctx,"r27"));
        event.registerEntityRenderer(FlightBlocks.R73.get(),ctx->new StoreRenderer<>(ctx,"r73"));
        event.registerEntityRenderer(FlightBlocks.STORM.get(), StormRenderer::new);
    }
}
