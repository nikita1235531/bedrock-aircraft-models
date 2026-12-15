package flightblocks;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="flightblocks")
public final class CabinNotices {
    private static final WeakHashMap<Entity,WeakReference<FlightPlane>> notices=new WeakHashMap<>();

    private static void send(FlightPlane plane,boolean incoming){
        if(plane.isRemoved() || plane.isWreck())return;
        for(var rider:plane.getPassengers())if(rider instanceof ServerPlayer player)
            PacketDistributor.sendToPlayer(player,new FlightLink.Alert(plane.getId(),incoming));
    }

    // Mirror SBW's existing warning at the recipient's block, not all audible sounds.
    @SubscribeEvent public static void onSound(PlayLevelSoundEvent.AtPosition event){
        if(!(event.getLevel() instanceof ServerLevel world) || event.getSound()==null)return;
        var id=event.getSound().value().getLocation();
        if(!id.getNamespace().equals("superbwarfare"))return;
        boolean incoming=id.getPath().equals("missile_warning");
        if(!incoming && !id.getPath().equals("locked_warning"))return;
        var block=BlockPos.containing(event.getPosition());
        for(var player:world.players()){
            if(player.getVehicle() instanceof FlightPlane p && player==p.getFirstPassenger()
                    && (p.getOnPos().equals(block) || player.getOnPos().equals(block)))send(p,incoming);
        }
    }

    static void launched(Entity flight, Entity recipient){
        if(recipient instanceof FlightPlane plane){
            notices.put(flight,new WeakReference<>(plane));
            send(plane,true);
        }
    }
    @SubscribeEvent public static void refresh(EntityTickEvent.Post event){
        var entity=event.getEntity();
        if(!(entity instanceof AmwInterceptor) || entity.level().isClientSide || entity.tickCount%10!=0)return;
        var ref=notices.get(entity);
        if(ref==null)return;
        var p=ref.get();
        if(p==null || !entity.isAlive() || p.isRemoved() || p.isWreck() || entity.level()!=p.level())notices.remove(entity);
        else send(p,true);
    }
}
