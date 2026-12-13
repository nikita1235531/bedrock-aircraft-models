package flightblocks;

import com.atsuishio.superbwarfare.client.renderer.entity.BasicVehicleRenderer;
import com.atsuishio.superbwarfare.client.renderer.projectile.BasicProjectileRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid="flightblocks", value=Dist.CLIENT, bus=EventBusSubscriber.Bus.MOD)
public final class Client {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(FlightBlocks.MIG.get(), BasicVehicleRenderer::new);
        event.registerEntityRenderer(FlightBlocks.FLANKER.get(), BasicVehicleRenderer::new);
        event.registerEntityRenderer(FlightBlocks.FENCER.get(), BasicVehicleRenderer::new);
        event.registerEntityRenderer(FlightBlocks.STORM.get(), BasicProjectileRenderer::new);
    }
}
