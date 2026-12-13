package flightblocks;

import com.atsuishio.superbwarfare.entity.vehicle.A10Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

final class FlightPlane extends A10Entity {
    FlightPlane(EntityType<A10Entity> type, Level level) {
        super(type, level);
    }

    // Keep the chase camera in F5 even if the selected SBW profile requests a zoom camera.
    @Override @OnlyIn(Dist.CLIENT)
    public Vec3 getCameraPosition(float partial, Player player, boolean zoom, boolean firstPerson) {
        if (FlightMap.tracking(this)) return FlightMap.camera(partial);
        return super.getCameraPosition(partial, player, zoom && firstPerson, firstPerson);
    }

    @Override @OnlyIn(Dist.CLIENT)
    public Vec2 getCameraRotation(float partial, Player player, boolean zoom, boolean firstPerson) {
        if (FlightMap.tracking(this)) return FlightMap.rotation();
        return super.getCameraRotation(partial, player, zoom && firstPerson, firstPerson);
    }
}
