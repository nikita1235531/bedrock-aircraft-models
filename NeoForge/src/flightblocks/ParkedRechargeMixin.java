package flightblocks.mixin;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.inventory.handler.VehicleContainerHandler;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = VehicleEntity.class, remap = false)
abstract class ParkedRechargeMixin {
    @Redirect(method = "baseTick", at = @At(value = "INVOKE",
        target = "Lcom/atsuishio/superbwarfare/inventory/handler/VehicleContainerHandler;getItems()Lnet/minecraft/core/NonNullList;"),
        require = 1)
    private NonNullList<ItemStack> flightblocks$rechargeInventory(VehicleContainerHandler inventory) {
        VehicleEntity vehicle = (VehicleEntity)(Object)this;
        if ("flightblocks".equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .getKey(vehicle.getType()).getNamespace()) &&
                (vehicle.level().isClientSide || !vehicle.onGround() ||
                 vehicle.getDeltaMovement().horizontalDistanceSqr() > .0016)) {
            return NonNullList.create();
        }
        return inventory.getItems();
    }
}
