package flightblocks;

import java.util.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid="flightblocks")
public final class FlightLink {
    private static final TicketType<Integer> CAMERA=TicketType.create("flightblocks_camera",Integer::compare,8);
    private static final Map<ServerPlayer,Feed> feeds=new WeakHashMap<>();
    static final class Feed {
        final UUID target;
        final int id;
        int missed;
        final Set<ChunkPos> sent=new HashSet<>();
        Feed(Entity entity){target=entity.getUUID();id=entity.getId();}
    }
    public record Replay(net.minecraft.nbt.CompoundTag data) implements CustomPacketPayload {
        static final Type<Replay> TYPE=new Type<>(FlightBlocks.id("impact_replay"));
        static final StreamCodec<io.netty.buffer.ByteBuf,Replay> CODEC=ByteBufCodecs.COMPOUND_TAG.map(Replay::new,Replay::data);
        public Type<Replay> type(){return TYPE;}
    }
    public record Select(int id) implements CustomPacketPayload {
        static final Type<Select> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","select"));
        public Type<Select> type(){return TYPE;}
    }
    public record ViewSample(int id,Vec3 pos,float yaw,float pitch,int age,int lit,int burn,int kind,float speed,double distance) implements CustomPacketPayload {
        static final Type<ViewSample> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","view_sample"));
        public Type<ViewSample> type(){return TYPE;}
        static final StreamCodec<net.minecraft.network.FriendlyByteBuf,ViewSample> CODEC=StreamCodec.of((buf,s)->{
            buf.writeVarInt(s.id);buf.writeVec3(s.pos);
            buf.writeFloat(s.yaw);buf.writeFloat(s.pitch);buf.writeVarInt(s.age);
            buf.writeInt(s.lit);buf.writeVarInt(s.burn);
            buf.writeByte(s.kind);buf.writeFloat(s.speed);buf.writeDouble(s.distance);
        },buf->new ViewSample(buf.readVarInt(),buf.readVec3(),buf.readFloat(),buf.readFloat(),buf.readVarInt(),buf.readInt(),buf.readVarInt(),buf.readUnsignedByte(),buf.readFloat(),buf.readDouble()));
    }
    public record Burst(Vec3 center,float power,byte kind,Vec3 path) implements CustomPacketPayload {
        static final Type<Burst> TYPE=new Type<>(FlightBlocks.id("burst"));
        static final StreamCodec<net.minecraft.network.FriendlyByteBuf,Burst> CODEC=StreamCodec.of((buf,s)->{
            buf.writeVec3(s.center);buf.writeFloat(s.power);buf.writeByte(s.kind);buf.writeVec3(s.path);
        },buf->new Burst(buf.readVec3(),buf.readFloat(),buf.readByte(),buf.readVec3()));
        public Type<Burst> type(){return TYPE;}
    }
    public record Tile(ClientboundLevelChunkWithLightPacket data) implements CustomPacketPayload {
        static final Type<Tile> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","tile"));
        public Type<Tile> type(){return TYPE;}
    }

    static void network(RegisterPayloadHandlersEvent event){
        var r=event.registrar(FlightBlocks.PROTOCOL);
        // Accept replay packets from older servers without opening an overlay.
        r.playToClient(Burst.TYPE,Burst.CODEC,(msg,ctx)->MissileFx.blast(msg));
        r.playToClient(Replay.TYPE,Replay.CODEC,(msg,ctx)->{});
        r.playToClient(ViewSample.TYPE,ViewSample.CODEC,(msg,ctx)->Tactical.sampleCamera(msg));
        r.playToServer(Select.TYPE,ByteBufCodecs.VAR_INT.map(Select::new,Select::id),(msg,ctx)->{
            ServerPlayer p=(ServerPlayer)ctx.player();
            if(msg.id()<0){feeds.remove(p);return;}

            if(!(p.getVehicle() instanceof Jet jet))return;
            Entity e=Missile.resolve(p.serverLevel(),msg.id());
            if(Missile.tracked(e)&&e.isAlive()&&Missile.own(e,jet)){
                var old=feeds.get(p);
                if(old==null||!old.target.equals(e.getUUID()))feeds.put(p,new Feed(e));
            }else end(p,msg.id());
        });
        r.playToClient(Tile.TYPE,ClientboundLevelChunkWithLightPacket.STREAM_CODEC.map(Tile::new,Tile::data),
            (msg,ctx)->RemoteView.receive(msg.data()));
    }

    private static void end(ServerPlayer p,int id){
        feeds.remove(p);
        PacketDistributor.sendToPlayer(p,new ViewSample(id,Vec3.ZERO,0,0,-1,-1,0,0,0,0));
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        Feed feed=feeds.get(p);
        if(feed==null)return;
        ServerLevel world=p.serverLevel();
        if(!(p.getVehicle() instanceof Jet jet)){end(p,feed.id);return;}
        Entity e=Missile.resolve(world,feed.id);
        if(e==null && ++feed.missed<=8)return;
        if(!Missile.tracked(e)||!e.isAlive()||!feed.target.equals(e.getUUID())||!Missile.own(e,jet)){
            end(p,feed.id);return;
        }
        feed.missed=0;
        var round=e instanceof Missile m?m:null;
        int age=round==null?e.tickCount:round.age();
        PacketDistributor.sendToPlayer(p,new ViewSample(feed.id,round==null?e.position():round.track(),e.getYRot(),e.getXRot(),age,round==null?-1:round.lit(),round==null?0:round.burn(),
            Missile.store(e).ordinal(),(float)e.getDeltaMovement().length()*72,jet.distanceTo(e)));
        ChunkPos center=new ChunkPos(net.minecraft.core.BlockPos.containing(round==null?e.position():round.track()));
        var cache=world.getChunkSource();
        cache.addRegionTicket(CAMERA,center,2,p.getId());
        feed.sent.removeIf(c->c.getChessboardDistance(center)>3);
        if(p.chunkPosition().getChessboardDistance(center)<2){feed.sent.clear();return;}
        int count=0;
        for(int r=0;r<=2;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            var pos=new ChunkPos(center.x+x,center.z+z);
            if(feed.sent.contains(pos))continue;
            var chunk=cache.getChunkNow(pos.x,pos.z);
            if(chunk==null)continue;
            PacketDistributor.sendToPlayer(p,new Tile(new ClientboundLevelChunkWithLightPacket(chunk,cache.getLightEngine(),null,null)));
            feed.sent.add(pos);
            if(++count>=2)return;
        }
    }
}
