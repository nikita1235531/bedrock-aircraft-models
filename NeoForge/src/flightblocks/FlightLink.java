package flightblocks;

import java.util.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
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
    public record Cycle(int id) implements CustomPacketPayload {
        static final Type<Cycle> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","cycle"));
        public Type<Cycle> type(){return TYPE;}
    }
    public record Contact(int id) implements CustomPacketPayload {
        static final Type<Contact> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","map_contact"));
        public Type<Contact> type(){return TYPE;}
    }
    public record Select(int id) implements CustomPacketPayload {
        static final Type<Select> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","select"));
        public Type<Select> type(){return TYPE;}
    }
    public record Transfer(int plane,int original,int replacement) implements CustomPacketPayload {
        static final Type<Transfer> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","transfer"));
        public Type<Transfer> type(){return TYPE;}
    }
    public record ViewSample(int id,Vec3 pos,float yaw,float pitch,int age,int kind,float speed,double distance) implements CustomPacketPayload {
        static final Type<ViewSample> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","view_sample"));
        public Type<ViewSample> type(){return TYPE;}
        static final StreamCodec<net.minecraft.network.FriendlyByteBuf,ViewSample> CODEC=StreamCodec.of((buf,s)->{
            buf.writeVarInt(s.id);buf.writeVec3(s.pos);
            buf.writeFloat(s.yaw);buf.writeFloat(s.pitch);buf.writeVarInt(s.age);
            buf.writeByte(s.kind);buf.writeFloat(s.speed);buf.writeDouble(s.distance);
        },buf->new ViewSample(buf.readVarInt(),buf.readVec3(),buf.readFloat(),buf.readFloat(),buf.readVarInt(),buf.readUnsignedByte(),buf.readFloat(),buf.readDouble()));
    }
    public record Tile(ClientboundLevelChunkWithLightPacket data) implements CustomPacketPayload {
        static final Type<Tile> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","tile"));
        public Type<Tile> type(){return TYPE;}
    }
    public record Trick(int id,int kind) implements CustomPacketPayload {
        static final Type<Trick> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","trick"));
        public Type<Trick> type(){return TYPE;}
    }
    public record Fold(int id) implements CustomPacketPayload {
        static final Type<Fold> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","fold"));
        public Type<Fold> type(){return TYPE;}
    }
    public record Alert(int id,boolean incoming) implements CustomPacketPayload {
        static final Type<Alert> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","alert"));
        public Type<Alert> type(){return TYPE;}
    }
    public record Rack(int id,int slot) implements CustomPacketPayload {
        static final Type<Rack> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","rack"));
        public Type<Rack> type(){return TYPE;}
    }
    public record Surface(int plane,int serial,int x,int z) implements CustomPacketPayload {
        static final Type<Surface> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","surface"));
        public Type<Surface> type(){return TYPE;}
    }
    public record Height(int plane,int serial,int x,int y,int z) implements CustomPacketPayload {
        static final Type<Height> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","height"));
        public Type<Height> type(){return TYPE;}
    }
    public record Nav(int id,int x,int y,int z,boolean clear) implements CustomPacketPayload {
        static final Type<Nav> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","waypoint"));
        public Type<Nav> type(){return TYPE;}
    }
    static void network(RegisterPayloadHandlersEvent event){
        var r=event.registrar("8");
        r.playToServer(Surface.TYPE,StreamCodec.composite(ByteBufCodecs.VAR_INT,Surface::plane,
            ByteBufCodecs.VAR_INT,Surface::serial,ByteBufCodecs.VAR_INT,Surface::x,ByteBufCodecs.VAR_INT,Surface::z,
            Surface::new),(msg,ctx)->MapSurface.request((ServerPlayer)ctx.player(),msg));
        r.playToClient(Height.TYPE,StreamCodec.composite(ByteBufCodecs.VAR_INT,Height::plane,
            ByteBufCodecs.VAR_INT,Height::serial,ByteBufCodecs.VAR_INT,Height::x,ByteBufCodecs.VAR_INT,Height::y,
            ByteBufCodecs.VAR_INT,Height::z,Height::new),(msg,ctx)->FlightMap.height(msg));
        r.playToServer(Trick.TYPE,StreamCodec.composite(ByteBufCodecs.VAR_INT,Trick::id,
            ByteBufCodecs.VAR_INT,Trick::kind,Trick::new),(msg,ctx)->{
            if(ctx.player() instanceof ServerPlayer player && player.getVehicle() instanceof FlightPlane plane
                    && plane.getId()==msg.id() && msg.kind()>=0 && msg.kind()<Maneuver.Kind.values().length)
                plane.startTrick(player,Maneuver.Kind.values()[msg.kind()]);
        });
        r.playToServer(Rack.TYPE,StreamCodec.composite(ByteBufCodecs.VAR_INT,Rack::id,
            ByteBufCodecs.VAR_INT,Rack::slot,Rack::new),(msg,ctx)->{
            var player=ctx.player();
            if(player.getVehicle() instanceof FlightPlane plane && plane.getId()==msg.id()
                    && plane.getSeatIndex(player)==0 && !plane.isWreck()
                    && msg.slot()>=0 && msg.slot()<(plane.isMig()?1:2)){
                plane.changeWeapon(0,msg.slot(),false);
            }
        });
        r.playToServer(Nav.TYPE,StreamCodec.composite(ByteBufCodecs.VAR_INT,Nav::id,
            ByteBufCodecs.VAR_INT,Nav::x,ByteBufCodecs.VAR_INT,Nav::y,ByteBufCodecs.VAR_INT,Nav::z,ByteBufCodecs.BOOL,Nav::clear,Nav::new),(msg,ctx)->{
            var player=ctx.player();
            if(player.getVehicle() instanceof FlightPlane plane && plane.getId()==msg.id()
                    && plane.navigator(player) && !plane.isWreck()){
                var pos=new net.minecraft.core.BlockPos(msg.x(),msg.y(),msg.z());
                if(msg.clear())plane.waypoint(null);
                else if(!plane.level().isOutsideBuildHeight(pos) && plane.level().getWorldBorder().isWithinBounds(pos))plane.waypoint(pos);
            }
        });
        r.playToClient(Alert.TYPE,StreamCodec.composite(ByteBufCodecs.VAR_INT,Alert::id,
            ByteBufCodecs.BOOL,Alert::incoming,Alert::new),(msg,ctx)->AlertDisplay.receive(msg));
        r.playToClient(Scope.TYPE,ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(Scope.MAX_FIELDS)).map(Scope::new,Scope::data),
            (msg,ctx)->Cockpit.receive(msg.data()));
        r.playToServer(Cycle.TYPE,ByteBufCodecs.VAR_INT.map(Cycle::new,Cycle::id),(msg,ctx)->{
            var player=ctx.player();
            if(player.getVehicle() instanceof FlightPlane plane && plane.getId()==msg.id() && plane.isSu24()
                    && plane.getSeatIndex(player)==0 && !plane.isWreck()){
                plane.changeWeapon(0,1,true);
                String key=plane.stormSelected(player)?"storm_shadow":"r27";
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("weapon.flightblocks."+key),true);
            }
        });
        r.playToServer(Fold.TYPE,ByteBufCodecs.VAR_INT.map(Fold::new,Fold::id),(msg,ctx)->{
            if(ctx.player().getVehicle() instanceof FlightPlane plane && plane.getId()==msg.id()
                && plane.getFirstPassenger()==ctx.player())plane.toggleFold();
        });
        r.playToServer(Contact.TYPE,ByteBufCodecs.VAR_INT.map(Contact::new,Contact::id),(msg,ctx)->{
            if (ctx.player() instanceof ServerPlayer player && player.getVehicle() instanceof FlightPlane plane
                    && plane.getFirstPassenger() == player) {
                plane.selectContact(msg.id() < 0 ? null : MapContact.resolve(player.serverLevel(), msg.id()));
            }
        });
        r.playToClient(Transfer.TYPE,StreamCodec.composite(ByteBufCodecs.VAR_INT,Transfer::plane,
            ByteBufCodecs.VAR_INT,Transfer::original,ByteBufCodecs.VAR_INT,Transfer::replacement,
            Transfer::new),(msg,ctx)->FlightMap.transfer(msg));
        r.playToClient(ViewSample.TYPE,ViewSample.CODEC,(msg,ctx)->FlightMap.sampleCamera(msg));
        r.playToServer(Select.TYPE,ByteBufCodecs.VAR_INT.map(Select::new,Select::id),(msg,ctx)->{
            ServerPlayer p=(ServerPlayer)ctx.player();
            if(msg.id()<0){feeds.remove(p);return;}
            if(!(p.getVehicle() instanceof FlightPlane plane) || plane.isWreck())return;
            Entity e=MapContact.resolve(p.serverLevel(),msg.id());
            if(e==null)for(var candidate:ru.player.cruisemissiles.entity.MissileChunkKeeper.activeMissiles()){
                if(candidate.getId()==msg.id() && candidate.level()==p.level()){e=candidate;break;}
            }
            if(e!=null && own(p,e)){
                var old=feeds.get(p);
                if(old==null || !old.target.equals(e.getUUID()))feeds.put(p,new Feed(e));
            }else feeds.remove(p);
        });
        r.playToClient(Tile.TYPE,ClientboundLevelChunkWithLightPacket.STREAM_CODEC.map(Tile::new,Tile::data),
            (msg,ctx)->RemoteView.receive(msg.data()));
    }
    public static boolean own(ServerPlayer player,Entity e){
        if(!(player.getVehicle() instanceof FlightPlane plane) || e.isRemoved() || e.level()!=plane.level())return false;
        if(e instanceof AmwInterceptor flight)return flight.belongsTo(plane);
        if(e instanceof Projectile p && (p instanceof StormEntity || p instanceof com.atsuishio.superbwarfare.entity.projectile.Agm65Entity ||
            p instanceof com.atsuishio.superbwarfare.entity.projectile.SmallRocketEntity)){
            Entity owner=p.getOwner();
            return owner!=null && owner.getRootVehicle()==plane;
        }
        if(!e.hasCustomName())return false;
        String id=StormEntity.marker(e);
        return id!=null && id.startsWith("flightblocks/"+plane.getUUID()+"/");
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void impact(com.atsuishio.superbwarfare.api.event.ProjectileHitEvent.HitEntity hit){
        if(hit.getTarget() instanceof FlightPlane plane && !plane.level().isClientSide)
            plane.recordImpact(hit.getProjectile(),hit.getHitVec());
    }
    private static final java.util.Map<Entity,Trip> trips=new java.util.WeakHashMap<>();
    static final class Trip {
        Vec3 last;
        double distance;
        Trip(Vec3 start){last=start;}
        void sample(Vec3 next){distance+=last.distanceTo(next);last=next;}
    }
    static void track(Entity e){trips.put(e,new Trip(e.position()));}
    @SubscribeEvent public static void scope(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event){
        if(event.getLevel() instanceof ServerLevel level){
            trips.entrySet().removeIf(entry->{
                var e=entry.getKey();
                if(e.level()!=level)return false;
                if(e.isRemoved())return true;
                entry.getValue().sample(e.position());
                return false;
            });
            Scope.send(level);
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        MapSurface.tick(p);
        Feed feed=feeds.get(p);
        if(feed==null)return;
        ServerLevel world=p.serverLevel();
        Entity e=MapContact.resolve(world,feed.target);
        if(e==null && ++feed.missed<=8)return;
        if(e==null || !own(p,e) || !e.isAlive() || p.getVehicle() instanceof FlightPlane plane && plane.isWreck()){
            feeds.remove(p);
            PacketDistributor.sendToPlayer(p,new ViewSample(feed.id,Vec3.ZERO,0,0,-1,0,0,0));
            return;
        }
        feed.missed=0;
        String marker=StormEntity.marker(e);
        if(marker!=null || e instanceof StormEntity || e instanceof AmwInterceptor){
            long now=world.getGameTime();
            int age=(int)(now-SceneTime.start(marker,now,now-e.tickCount));
            int kind=e.getType()==FlightBlocks.R27.get()?1:e.getType()==FlightBlocks.R73.get()?2:3;
            double distance=e instanceof AmwInterceptor a?a.travelled():
                    trips.computeIfAbsent(e,key->new Trip(key.position())).distance;
            PacketDistributor.sendToPlayer(p,new ViewSample(feed.id,e.position(),e.getYRot(),e.getXRot(),age,
                    kind,(float)e.getDeltaMovement().length()*72,distance));
        }
        ChunkPos center=e.chunkPosition();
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
