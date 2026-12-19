package flightblocks;

import java.util.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import ru.player.cruisemissiles.entity.MissileChunkKeeper;
import ru.player.cruisemissiles.entity.SamMissileChunkKeeper;

/** Small, read-only map snapshots. Positive kinds denote foreign stores, negative ones ours. */
record Scope(List<Integer> data) implements CustomPacketPayload {
    static final Type<Scope> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","scope"));
    public Type<Scope> type(){return TYPE;}
    static final int DOT_FIELDS = 5;
    static final int MAX_FIELDS = 1 + DOT_FIELDS * 1024;
    private static final int NO_HUD_HEIGHT = Integer.MIN_VALUE;

    record Dot(int id, int kind, int x, int z, int hudY) {
        Dot(int id, int kind, int x, int z) {
            this(id, kind, x, z, NO_HUD_HEIGHT);
        }

        boolean selectable(){return kind>0 || kind==0 && hasHudHeight();}

        boolean hasHudHeight() {
            return hudY != NO_HUD_HEIGHT;
        }
    }
    private record Last(List<Integer> data,long tick){}
    private static final Map<ServerPlayer,Last> previous=new WeakHashMap<>();
    static void send(ServerLevel level){
        if(level.getGameTime()%5!=0)return;
        Set<Entity> sources=null;
        for(var player:level.players()){
            if(!(player.getVehicle() instanceof FlightPlane plane) || plane.isWreck()){previous.remove(player);continue;}
            if(sources==null){
                sources=new LinkedHashSet<>();
                for(Entity e:level.getAllEntities())
                    if(e instanceof com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity && AirTargets.eligible(e) || e instanceof StormEntity || e instanceof StoreRelease || e instanceof AmwInterceptor || e instanceof ru.player.cruisemissiles.entity.MissileEntity)
                        sources.add(e);
                sources.addAll(MissileChunkKeeper.activeMissiles());
                sources.addAll(SamMissileChunkKeeper.activeMissiles());
            }
            send(player,plane,sources);
        }
    }

    private static void send(ServerPlayer player,FlightPlane plane,Set<Entity> sources){
        ServerLevel level=player.serverLevel();
        List<Integer> fields=new ArrayList<>();
        fields.add(plane.getId());
        for(Entity e:sources){
            if(e==plane || e.level()!=level || !e.isAlive() || e.isRemoved() || e.isInvisibleTo(player))continue;
            boolean aircraft=e instanceof com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
            if(!FlightScale.visible(aircraft?0:1,e.getX()-plane.getX(),e.getZ()-plane.getZ()))continue;
            int kind;
            if(aircraft){
                if(!AirTargets.eligible(e))continue;
                kind=0;
            }else if(e instanceof StormEntity storm){
                // The standalone Flight Blocks entity has no AMW custom-name marker.
                var owner=storm.getOwner();
                if(owner==null)continue;
                var carrier=owner.getRootVehicle();
                if(carrier==plane)kind=-3;
                else {
                    if(!(carrier instanceof FlightPlane other))continue;
                    var pilot=plane.getFirstPassenger();
                    var otherPilot=other.getFirstPassenger();
                    if(pilot==null || otherPilot==null || pilot==otherPilot || pilot.isAlliedTo(otherPilot))continue;
                    kind=3;
                }
            }else if(e instanceof StoreRelease release){
                FlightPlane carrier = release.carrier();
                if (carrier == null) continue;
                kind = FlightBlocks.kind(e);
                if (carrier == plane) kind = -kind;
                else {
                    Entity pilot = carrier.getFirstPassenger();
                    if (pilot == null || pilot == player || player.isAlliedTo(pilot)) continue;
                }
            }else if(e instanceof AmwInterceptor flight){
                kind=FlightBlocks.kind(e);
                if(flight.belongsTo(plane))kind=-kind;
                else if(!flight.foreignTo(plane))continue;
            }else{
                String marker=StormEntity.marker(e);
                if (marker != null && marker.startsWith("flightblocks/"+plane.getUUID()+"/")) kind = -3;
                else if (MapContact.enemy(plane,e)) kind = marker == null ? 4 : 3;
                else continue;
            }
            fields.add(e.getId()); fields.add(kind);
            fields.add((int)Math.round(e.getX())); fields.add((int)Math.round(e.getZ()));
            boolean showOnHud = (kind != 0 || MapContact.enemy(plane,e)) && !(e instanceof StoreRelease)
                && FlightScale.hudRange(plane.distanceToSqr(e));
            fields.add(showOnHud ? (int) Math.round(e.getBoundingBox().getCenter().y) : NO_HUD_HEIGHT);
            if (fields.size() >= MAX_FIELDS) break;
        }
        Last last=previous.get(player);
        long now=level.getGameTime();
        if(last!=null && !Presentation.send(last.data().equals(fields),now-last.tick()))return;
        PacketDistributor.sendToPlayer(player,new Scope(fields));
        previous.put(player,new Last(fields,now));
    }
}
