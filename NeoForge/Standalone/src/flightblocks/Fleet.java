package flightblocks;

import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.*;

final class Fleet {
    static final List<DeferredItem<Item>> items=new ArrayList<>();
    static final Map<String,DeferredHolder<EntityType<?>,EntityType<Drone>>> drones=new LinkedHashMap<>();
    static final Map<String,DeferredHolder<EntityType<?>,EntityType<Vehicle>>> vehicles=new LinkedHashMap<>();
    static DeferredHolder<EntityType<?>,EntityType<VehicleRound>> round;
    static DeferredHolder<EntityType<?>,EntityType<Scrap>> scrap;
    static void register(DeferredRegister<EntityType<?>> entities,DeferredRegister.Items registry,IEventBus bus){
        scrap=entities.register("machine_debris",()->EntityType.Builder.<Scrap>of(Scrap::new,MobCategory.MISC)
            .sized(.5f,.2f).clientTrackingRange(6).updateInterval(2).build(FlightBlocks.id("machine_debris").toString()));
        round=entities.register("vehicle_round",()->EntityType.Builder.<VehicleRound>of(VehicleRound::new,MobCategory.MISC)
            .sized(.32f,.32f).clientTrackingRange(24).updateInterval(1).build(FlightBlocks.id("vehicle_round").toString()));
        items.add(registry.register("vehicle_round",()->new Item(new Item.Properties())));
        for(String id:List.of("kvn","kvn_training","mavic_3t","lancet","molniya_2","shahed136","shahed136_black")){
            drones.put(id,entities.register(id,()->EntityType.Builder.<Drone>of((type,l)->new Drone(type,l,id),MobCategory.MISC)
                .sized(.55f,.34f).clientTrackingRange(32).updateInterval(1).build(FlightBlocks.id(id).toString())));
            item(registry,id);
        }
        item(registry,"fpv_fiber");
        for(String id:List.of("buk_fire_station","buk_m2e","buk_radar","kf51_panther","d30","iskander_m","iskander_k","helicopter","pantsir_s1","tor_m2")){
            vehicles.put(id,entities.register(id,()->EntityType.Builder.<Vehicle>of((type,l)->new Vehicle(type,l,id),MobCategory.MISC)
                .sized(id.equals("pantsir_s1")?2.6f:id.equals("tor_m2")?3.0f:2.4f,id.equals("pantsir_s1")||id.equals("tor_m2")?2.9f:1.8f).clientTrackingRange(32).updateInterval(1).build(FlightBlocks.id(id).toString())));
            item(registry,id);
        }
        bus.addListener(Fleet::network);
    }
    static void item(DeferredRegister.Items registry,String id){
        items.add(registry.register(id,()->new Item(new Item.Properties().stacksTo(1)){
            @Override public InteractionResult useOn(UseOnContext ctx){
                var p=ctx.getPlayer();
                var level=ctx.getLevel();
                if(p==null||p.isSpectator())return InteractionResult.FAIL;
                if(level.isClientSide)return InteractionResult.SUCCESS;
                boolean optical=id.equals("fpv_fiber");
                Entity e=vehicles.containsKey(id)?vehicles.get(id).get().create(level):
                    drones.get(optical?"kvn":id).get().create(level);
                if(e==null)return InteractionResult.FAIL;
                var pos=ctx.getClickedPos().relative(ctx.getClickedFace());
                e.moveTo(pos.getX()+.5,pos.getY()+.05,pos.getZ()+.5,p.getYRot(),0);
                if(e instanceof Vehicle v){
                    var tag=ctx.getItemInHand().getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
                    if(tag.contains("VehicleState"))v.readAdditionalSaveData(tag.getCompound("VehicleState"));
                }
                if(optical)((Drone)e).flightblocks$wire(p.blockPosition(),false);
                if(!level.noCollision(e)||!level.addFreshEntity(e))return InteractionResult.FAIL;
                ctx.getItemInHand().consume(1,p);
                return InteractionResult.CONSUME;
            }
        }));
    }
    record Launch(int station,net.minecraft.core.BlockPos pos) implements CustomPacketPayload{
        static final Type<Launch> TYPE=new Type<>(FlightBlocks.id("fleet_launch"));
        static final StreamCodec<RegistryFriendlyByteBuf,Launch> CODEC=StreamCodec.of(
            (b,v)->b.writeVarInt(v.station).writeBlockPos(v.pos),b->new Launch(b.readVarInt(),b.readBlockPos()));
        public Type<Launch> type(){return TYPE;}
    }
    record Console(int station,int action,int expected) implements CustomPacketPayload{
        static final Type<Console> TYPE=new Type<>(FlightBlocks.id("fleet_console"));
        static final StreamCodec<RegistryFriendlyByteBuf,Console> CODEC=StreamCodec.of(
            (b,v)->b.writeVarInt(v.station).writeVarInt(v.action).writeVarInt(v.expected),
            b->new Console(b.readVarInt(),b.readVarInt(),b.readVarInt()));
        public Type<Console> type(){return TYPE;}
    }
    /** Air picture for the crew of one station. */
    record Air(int station,List<AirDefense.Track> tracks) implements CustomPacketPayload{
        static final Type<Air> TYPE=new Type<>(FlightBlocks.id("air_picture"));
        private static final int LIMIT=64;
        static final StreamCodec<RegistryFriendlyByteBuf,Air> CODEC=StreamCodec.of((b,v)->{
            b.writeVarInt(v.station);
            b.writeVarInt(Math.min(LIMIT,v.tracks.size()));
            for(int i=0;i<Math.min(LIMIT,v.tracks.size());i++){
                var t=v.tracks.get(i);
                b.writeVarInt(t.id()).writeByte(t.kind()).writeByte(t.flags());
                b.writeVec3(t.pos());
                b.writeFloat((float)t.motion().x).writeFloat((float)t.motion().y).writeFloat((float)t.motion().z);
            }
        },b->{
            int station=b.readVarInt(),n=Math.clamp(b.readVarInt(),0,LIMIT);
            var list=new ArrayList<AirDefense.Track>(n);
            for(int i=0;i<n;i++)list.add(new AirDefense.Track(b.readVarInt(),b.readByte(),b.readByte(),b.readVec3(),
                new net.minecraft.world.phys.Vec3(b.readFloat(),b.readFloat(),b.readFloat())));
            return new Air(station,list);
        });
        public Type<Air> type(){return TYPE;}
    }
    record Pick(int station,int contact) implements CustomPacketPayload{
        static final Type<Pick> TYPE=new Type<>(FlightBlocks.id("station_pick"));
        static final StreamCodec<RegistryFriendlyByteBuf,Pick> CODEC=StreamCodec.of(
            (b,v)->b.writeVarInt(v.station).writeVarInt(v.contact),b->new Pick(b.readVarInt(),b.readVarInt()));
        public Type<Pick> type(){return TYPE;}
    }
    record Signal(int id,net.minecraft.world.phys.Vec3 pos,byte cue) implements CustomPacketPayload{
        static final Type<Signal> TYPE=new Type<>(FlightBlocks.id("station_audio"));
        static final StreamCodec<RegistryFriendlyByteBuf,Signal> CODEC=StreamCodec.of(
            (b,v)->b.writeVarInt(v.id).writeDouble(v.pos.x).writeDouble(v.pos.y).writeDouble(v.pos.z).writeByte(v.cue),
            b->new Signal(b.readVarInt(),new net.minecraft.world.phys.Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readByte()));
        public Type<Signal> type(){return TYPE;}
    }
    record Open(int id) implements CustomPacketPayload{
        static final Type<Open> TYPE=new Type<>(FlightBlocks.id("monitor"));
        public Type<Open> type(){return TYPE;}
    }
    record Control(int id,int keys,float yaw,float pitch) implements CustomPacketPayload{
        static final Type<Control> TYPE=new Type<>(FlightBlocks.id("vehicle_input"));
        static final StreamCodec<RegistryFriendlyByteBuf,Control> CODEC=StreamCodec.of(
            (b,v)->b.writeVarInt(v.id).writeInt(v.keys).writeFloat(v.yaw).writeFloat(v.pitch),
            b->new Control(b.readVarInt(),b.readInt(),b.readFloat(),b.readFloat()));
        public Type<Control> type(){return TYPE;}
    }
    static void network(RegisterPayloadHandlersEvent e){
        var r=e.registrar(FlightBlocks.PROTOCOL);
        r.playToServer(Launch.TYPE,Launch.CODEC,(v,c)->{
            var p=c.player();
            if(p.getVehicle() instanceof Vehicle station&&station.getId()==v.station&&station.getFirstPassenger()==p)
                station.requestLaunch(p,v.pos);
        });
        r.playToServer(Console.TYPE,Console.CODEC,(v,c)->{
            var p=c.player();
            if(p.getVehicle() instanceof Vehicle station&&station.getFirstPassenger()==p&&station.getId()==v.station)
                station.consoleAction(v.action,v.expected,(ServerPlayer)p);
        });
        r.playToServer(Pick.TYPE,Pick.CODEC,(v,c)->{
            var p=c.player();
            if(p.getVehicle() instanceof Vehicle station&&station.getFirstPassenger()==p&&station.getId()==v.station&&station.sam())
                station.air.pick(v.contact);
        });
        r.playToClient(Air.TYPE,Air.CODEC,(v,c)->FleetScope.receive(v));
        r.playToClient(Signal.TYPE,Signal.CODEC,(v,c)->StationSound.receive(v));
        r.playToClient(Open.TYPE,ByteBufCodecs.VAR_INT.map(Open::new,Open::id),(v,c)->PilotView.open(v.id));
        r.playToServer(Control.TYPE,Control.CODEC,(v,c)->{
            if(!(c.player() instanceof ServerPlayer p)||!Float.isFinite(v.yaw)||!Float.isFinite(v.pitch))return;
            if(p.level().getEntity(v.id) instanceof Drone d)d.input(p,v);
            else if(p.getVehicle() instanceof Vehicle vehicle && vehicle.getId()==v.id && vehicle.getFirstPassenger()==p)
                vehicle.input(v.keys);
        });
    }
}
