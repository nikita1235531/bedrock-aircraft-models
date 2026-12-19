package flightblocks;

import java.util.HashSet;
import java.util.List;
import com.atsuishio.superbwarfare.client.RenderHelper;
import com.atsuishio.superbwarfare.client.overlay.VehicleMainWeaponHudOverlay;
import com.atsuishio.superbwarfare.entity.projectile.MissileProjectile;
import com.atsuishio.superbwarfare.tools.VectorTool;
import com.atsuishio.superbwarfare.tools.VectorToolKt;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import ru.player.cruisemissiles.entity.Buk9M317MissileEntity;
import ru.player.cruisemissiles.entity.MissileEntity;

public final class AirMarkerHud {
    private static final ResourceLocation FRAME = ResourceLocation.fromNamespaceAndPath(
        "superbwarfare", "textures/overlay/frame/frame_green.png");

    private AirMarkerHud() {}

    static boolean missile(Entity target) {
        return !(target instanceof StoreRelease)
            && (target instanceof MissileProjectile || target instanceof MissileEntity
                || target instanceof Buk9M317MissileEntity);
    }

    public static List<? extends Entity> filter(Player player, List<? extends Entity> candidates) {
        if (candidates == null || !(player.getVehicle() instanceof FlightPlane plane)) return candidates;
        return candidates.stream().filter(target -> AirTargets.eligible(player, target)
            && (!missile(target) || FlightScale.hudRange(plane.position().distanceToSqr(target.position()))))
            .toList();
    }

    static void render(GuiGraphics gui, Player player, FlightPlane plane, float partial) {
        if (!AirTargets.restricted(player) || plane.isWreck()) return;
        var overlay = VehicleMainWeaponHudOverlay.INSTANCE;
        if (!overlay.shouldRender()) return;
        var nativeMarkers = filter(player, overlay.getEntities());
        var nativeIds = new HashSet<Integer>();
        if (nativeMarkers != null) {
            for (Entity entity : nativeMarkers) nativeIds.add(entity.getId());
        }
        Vec3 origin = plane.getPosition(partial);
        for (Scope.Dot dot : Cockpit.dots(plane)) {
            if (dot.kind()==0 || !dot.hasHudHeight() || nativeIds.contains(dot.id())) continue;
            Entity entity = plane.level().getEntity(dot.id());
            if (entity != null && (!missile(entity) || !AirTargets.eligible(entity)
                    || entity.isInvisibleTo(player))) continue;
            Vec3 position = entity == null ? new Vec3(dot.x(), dot.hudY(), dot.z())
                : VectorTool.lerpGetEntityBoundingBoxCenter(entity, partial);
            if (!FlightScale.hudRange(origin.distanceToSqr(position))) continue;
            Vec3 screen = VectorToolKt.worldToScreen(position);
            if (!(screen.z > 0 && screen.x >= 0 && screen.x < gui.guiWidth()
                    && screen.y >= 0 && screen.y < gui.guiHeight())) continue;
            RenderHelper.preciseBlitWithColor(gui, FRAME, (float) screen.x - 12, (float) screen.y - 12,
                0, 0, 24, 24, 24, 24, -1);
        }
    }
}
