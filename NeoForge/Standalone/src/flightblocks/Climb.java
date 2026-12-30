package flightblocks;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.network.FriendlyByteBuf;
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
 * Walking to a seat and back. The server sends the whole route once, then both sides run along it by the clock,
 * so the pilot's own view never waits for a packet.
 */
@EventBusSubscriber(modid="flightblocks")
public final class Climb {
    /** Corners are rounded over this many ticks. */
    static final int ROUND=10;

    /** Points are the feet in the world, ticks the time between them. side: where the ladder stands. turn: tick from which the view follows yaw. cab: a door instead of a cockpit sill. */
    record Route(Vec3[] points,int[] ticks,float yaw,int side,int turn,boolean leaving,boolean cab,Mount mount){
        Route(Vec3[] points,int[] ticks,float yaw,int side,int turn,boolean leaving,boolean cab){this(points,ticks,yaw,side,turn,leaving,cab,null);}
        /** Into a ground vehicle or out of it. */
        Route(Mount m){this(new Vec3[]{m.start(),m.start()},new int[]{1},m.yaw(),0,0,m.leaving(),true,m);}
        int total(){if(mount!=null)return mount.total();int n=ROUND;for(int t:ticks)n+=t;return n;}
        private Vec3 raw(double time){
            if(time<=0)return points[0];
            for(int i=0;i<ticks.length;i++){
                if(time<ticks[i])return points[i].lerp(points[i+1],time/ticks[i]);
                time-=ticks[i];
            }
            return points[points.length-1];
        }
        /** Constant pace with soft starts, stops and corners. */
        Vec3 at(double tick){
            if(mount!=null)return mount.at(Math.min(tick,mount.total()));
            Vec3 sum=Vec3.ZERO;
            for(int i=0;i<=ROUND;i++)sum=sum.add(raw(tick-i).scale(i==0||i==ROUND?.5:1));
            return sum.scale(1./ROUND);
        }
        Route back(float yaw){
            int n=points.length;var p=new Vec3[n];var t=new int[n-1];
            for(int i=0;i<n;i++)p[i]=points[n-1-i];
            for(int i=0;i<n-1;i++)t[i]=ticks[n-2-i];
            return new Route(p,t,yaw,side,0,true,cab);
        }
        void write(FriendlyByteBuf b){
            b.writeVarInt(points.length);
            for(var p:points)b.writeVec3(p);
            for(int t:ticks)b.writeVarInt(t);
            b.writeFloat(yaw).writeVarInt(side+1).writeVarInt(turn).writeBoolean(leaving).writeBoolean(cab).writeBoolean(mount!=null);
            if(mount!=null)mount.write(b);
        }
        static Route read(FriendlyByteBuf b){
            int n=Math.clamp(b.readVarInt(),2,8);var p=new Vec3[n];var t=new int[n-1];
            for(int i=0;i<n;i++)p[i]=b.readVec3();
            for(int i=0;i<n-1;i++)t[i]=Math.clamp(b.readVarInt(),1,400);
            return new Route(p,t,b.readFloat(),b.readVarInt()-1,b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readBoolean()?Mount.read(b):null);
        }
    }
    static int pace(double distance,double speed){return Math.max(3,(int)Math.ceil(distance/speed));}

    record Track(int player,Route route) implements CustomPacketPayload{
        static final Type<Track> TYPE=new Type<>(FlightBlocks.id("climb"));
        static final StreamCodec<RegistryFriendlyByteBuf,Track> CODEC=StreamCodec.of(
            (b,v)->{b.writeVarInt(v.player);b.writeBoolean(v.route!=null);if(v.route!=null)v.route.write(b);},
            b->new Track(b.readVarInt(),b.readBoolean()?Route.read(b):null));
        public Type<Track> type(){return TYPE;}
    }
    static void network(RegisterPayloadHandlersEvent event){
        event.registrar(FlightBlocks.PROTOCOL).playToClient(Track.TYPE,Track.CODEC,(v,c)->BoardingAnimation.receive(v));
    }

    private record Walk(Route route,Entity carrier,BooleanSupplier valid,Runnable done,int[] step){}
    private static final Map<UUID,Walk> ACTIVE=new ConcurrentHashMap<>();
    /** While true the server moves this player and ignores his own position packets. */
    public static boolean busy(Player p){return ACTIVE.containsKey(p.getUUID());}

    static void start(ServerPlayer p,Entity carrier,Route route,BooleanSupplier valid,Runnable done){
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
        Vec3 next=route.at(++walk.step[0]);
        boolean gone=!p.isAlive()||p.isPassenger()||p.level()!=walk.carrier.level()||!walk.carrier.isAlive()||p.position().distanceToSqr(next)>4;
        if(gone||!walk.valid.getAsBoolean()||!route.leaving&&p.isShiftKeyDown()&&walk.step[0]>4){stop(p);return;}
        if(!p.level().noBlockCollision(p,p.getBoundingBox().expandTowards(next.subtract(p.position())).deflate(.01))){
            Avionics.note(p,"Путь перекрыт");stop(p);return;
        }
        p.setPos(next);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();p.connection.resetPosition();
        if(walk.step[0]<route.total())return;
        ACTIVE.remove(p.getUUID());
        if(route.leaving)p.teleportTo(next.x,next.y,next.z);
        walk.done.run();
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){ACTIVE.remove(event.getEntity().getUUID());}
}
