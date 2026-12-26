package flightblocks.mixin;

import java.util.UUID;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.player.cruisemissiles.entity.BukFireStationEntity;
import ru.player.cruisemissiles.entity.BukRadarEntity;

@Mixin(value={BukFireStationEntity.class,BukRadarEntity.class},remap=false)
abstract class BukStationMixin {
    @Unique private UUID flightblocks$pending;

    // Remember a toggle only during deployment. A second press cancels it.
    @Inject(method="toggleRadar",at=@At("HEAD"),require=1)
    private void flightblocks$request(CallbackInfo ci){
        Entity e=(Entity)(Object)this;
        if(e.level().isClientSide || e.getFirstPassenger()==null)return;
        if(flightblocks$state(e).equals("DEPLOYING")){
            var id=e.getFirstPassenger().getUUID();
            flightblocks$pending=id.equals(flightblocks$pending)?null:id;
        }else flightblocks$pending=null;
    }

    @Unique private static String flightblocks$state(Entity e){
        return e instanceof BukFireStationEntity s?s.getDeployState().name():((BukRadarEntity)e).getDeployState().name();
    }

    @Inject(method="tick",at=@At("TAIL"),require=1)
    private void flightblocks$activate(CallbackInfo ci){
        if(flightblocks$pending==null)return;
        Entity e=(Entity)(Object)this;
        boolean occupied=e.getFirstPassenger()!=null && flightblocks$pending.equals(e.getFirstPassenger().getUUID());
        String state=flightblocks$state(e);
        if(occupied && state.equals("DEPLOYING"))return;
        flightblocks$pending=null;
        if(!occupied || !state.equals("DEPLOYED"))return;
        // Reuse AMW's component health checks and synced mode.
        if(e instanceof BukFireStationEntity s){
            if(s.getRadarMode()==BukFireStationEntity.RadarMode.OFF)s.toggleRadar();
        }else if(e instanceof BukRadarEntity r && r.getRadarMode()==BukRadarEntity.RadarMode.OFF)r.toggleRadar();
    }
}
