package flightblocks;

import java.util.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
        final Set<ChunkPos> sent=new HashSet<>();
        Feed(UUID target){this.target=target;}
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
    public record Nav(int id,int x,int z,boolean clear) implements CustomPacketPayload {
        static final Type<Nav> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","waypoint"));
        public Type<Nav> type(){return TYPE;}
    }
    static void network(RegisterPayloadHandlersEvent event){
        var r=event.registrar("6");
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
            ByteBufCodecs.VAR_INT,Nav::x,ByteBufCodecs.VAR_INT,Nav::z,ByteBufCodecs.BOOL,Nav::clear,Nav::new),(msg,ctx)->{
            var player=ctx.player();
            if(player.getVehicle() instanceof FlightPlane plane && plane.getId()==msg.id()
                    && plane.navigator(player) && !plane.isWreck()){
                var pos=new net.minecraft.core.BlockPos(msg.x(),0,msg.z());
                if(msg.clear())plane.waypoint(null);
                else if(plane.level().getWorldBorder().isWithinBounds(pos))plane.waypoint(pos);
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
        r.playToServer(Select.TYPE,ByteBufCodecs.VAR_INT.map(Select::new,Select::id),(msg,ctx)->{
            ServerPlayer p=(ServerPlayer)ctx.player();
            if(msg.id()<0){feeds.remove(p);return;}
            Entity e=p.level().getEntity(msg.id());
            if(e!=null && own(p,e)){
                var old=feeds.get(p);
                if(old==null || !old.target.equals(e.getUUID()))feeds.put(p,new Feed(e.getUUID()));
            }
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
    @SubscribeEvent public static void scope(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event){
        if(event.getLevel() instanceof ServerLevel level)Scope.send(level);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        Feed feed=feeds.get(p);
        if(feed==null)return;
        ServerLevel world=p.serverLevel();
        Entity e=world.getEntity(feed.target);
        if(e==null || !own(p,e)){feeds.remove(p);return;}
        ChunkPos center=e.chunkPosition();
        var cache=world.getChunkSource();
        cache.addRegionTicket(CAMERA,center,2,p.getId());
        feed.sent.removeIf(c->c.getChessboardDistance(center)>3);
        if(p.chunkPosition().getChessboardDistance(center)<4){feed.sent.clear();return;}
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
