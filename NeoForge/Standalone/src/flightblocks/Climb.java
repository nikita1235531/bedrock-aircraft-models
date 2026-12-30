package flightblocks;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Walking to a seat and back. The server names the route once, then both sides run along it by the clock,
 * so the pilot's own view never waits for a packet.
 */
@EventBusSubscriber(modid="flightblocks")
public final class Climb {
    static int pace(double distance,double speed){return Math.max(3,(int)Math.ceil(distance/speed));}

    /** No route: the climb is over. */
    record Track(int player,Mount route) implements CustomPacketPayload{
        static final Type<Track> TYPE=new Type<>(FlightBlocks.id("climb"));
        static final StreamCodec<RegistryFriendlyByteBuf,Track> CODEC=StreamCodec.of(
            (b,v)->{b.writeVarInt(v.player);b.writeBoolean(v.route!=null);if(v.route!=null)v.route.write(b);},
            b->new Track(b.readVarInt(),b.readBoolean()?Mount.read(b):null));
        public Type<Track> type(){return TYPE;}
    }
    static void network(RegisterPayloadHandlersEvent event){
        event.registrar(FlightBlocks.PROTOCOL).playToClient(Track.TYPE,Track.CODEC,(v,c)->BoardingAnimation.receive(v));
    }

    private record Walk(Mount route,Entity carrier,BooleanSupplier valid,Runnable done,int[] step){}
    private static final Map<UUID,Walk> ACTIVE=new ConcurrentHashMap<>();
    /** While true the server moves this player and ignores his own position packets. */
    public static boolean busy(Player p){return ACTIVE.containsKey(p.getUUID());}

    static void start(ServerPlayer p,Entity carrier,Mount route,BooleanSupplier valid,Runnable done){
        ACTIVE.put(p.getUUID(),new Walk(route,carrier,valid,done,new int[1]));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Track(p.getId(),route));
    }
    private static void stop(ServerPlayer p){
        ACTIVE.remove(p.getUUID());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Track(p.getId(),null));
        p.teleportTo(p.getX(),p.getY(),p.getZ());
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        var walk=ACTIVE.get(p.getUUID());
        if(walk==null)return;
        var route=walk.route;
        Vec3 next=route.at(Math.min(++walk.step[0],route.total()));
        boolean gone=!p.isAlive()||p.isPassenger()||p.level()!=walk.carrier.level()||!walk.carrier.isAlive()||p.position().distanceToSqr(next)>4;
        if(gone||!walk.valid.getAsBoolean()||!route.leaving()&&p.isShiftKeyDown()&&walk.step[0]>4){stop(p);return;}
        if(!p.level().noBlockCollision(p,p.getBoundingBox().expandTowards(next.subtract(p.position())).deflate(.01))){
            Avionics.note(p,"Путь перекрыт");stop(p);return;
        }
        p.setPos(next);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();p.connection.resetPosition();
        if(walk.step[0]<route.total())return;
        ACTIVE.remove(p.getUUID());
        if(route.leaving())p.teleportTo(next.x,next.y,next.z);
        walk.done.run();
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){ACTIVE.remove(event.getEntity().getUUID());}
}
