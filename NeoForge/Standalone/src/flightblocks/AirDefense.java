package flightblocks;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Search, tracking and fire control of one air defence vehicle. Runs on the server only. The crew
 * receives a list of tracks and sends back orders, so nothing here trusts the client.
 */
final class AirDefense {
    /** Ranges in blocks, slew in degrees per tick, gap between launches in ticks. */
    record Spec(double radar,double reach,double near,double guns,int tubes,Weapon round,float slew,int channels,int gap,int shells,float rest){}
    /** Launch range of every launcher. The radar sees further, so that even a cruise missile shows up at the full launch range. */
    static final int REACH=10000,RADAR=16200;
    static final Spec BUK=new Spec(RADAR,REACH,30,0,4,Weapon.M9317,3.2f,2,34,0,34);
    static final Spec DOME=new Spec(RADAR,0,0,0,0,null,0,0,0,0,0);
    static final Spec PANTSIR=new Spec(RADAR,REACH,18,Autocannon.RANGE-10,12,Weapon.E57E6,7.5f,4,14,1400,0);
    static final Spec TOR=new Spec(RADAR,REACH,14,0,16,Weapon.M9338,6.5f,4,12,0,0);
    static Spec spec(String model){
        return switch(model){
            case "buk_fire_station","buk_m2e" -> BUK;
            case "buk_radar" -> DOME;
            case "pantsir_s1" -> PANTSIR;
            case "tor_m2" -> TOR;
            default -> null;
        };
    }

    static final byte BOMB=100,DRONE=110,ROTOR=111,ROCKET=112;
    static final int FRIEND=1,HOSTILE=2,ENGAGED=4,REMOTE=8;
    /** kind: aircraft variant, 20 plus the ordinal of a missile, or one of the codes above. */
    record Track(int id,byte kind,byte flags,Vec3 pos,Vec3 motion){
        boolean friend(){return (flags&FRIEND)!=0;}
        boolean hostile(){return (flags&HOSTILE)!=0;}
        boolean engaged(){return (flags&ENGAGED)!=0;}
        boolean missile(){return kind>=20&&kind<BOMB||kind==BOMB||kind==ROCKET;}
        String code(){return kind<20?FlightBlocks.NAMES[kind]:kind<BOMB?Weapon.values()[kind-20].label:null;}
    }

    final Vehicle v;
    final Spec spec;
    final Autocannon cannon;
    private final Map<Integer,Track> tracks=new LinkedHashMap<>();
    private final Map<UUID,Missile> flights=new HashMap<>();
    private int cooldown,cells;
    boolean trigger;
    AirDefense(Vehicle v,Spec spec){
        this.v=v;this.spec=spec;
        cannon=spec.guns>0?new Autocannon(v):null;
    }
    boolean waiting(){return cooldown>0;}
    Collection<Track> tracks(){return tracks.values();}
    boolean sees(int id){return tracks.containsKey(id);}
    /** Command guidance lasts while the station lives, radiates and holds the track. */
    boolean guides(Entity target){return v.isAlive()&&v.armed()&&sees(target.getId());}

    // ---- Search

    private static final Map<ServerLevel,Sky> skies=new WeakHashMap<>();
    private record Sky(long tick,List<Entity> objects){}
    private static List<Entity> sky(ServerLevel level){
        var old=skies.get(level);
        long now=level.getGameTime();
        if(old!=null&&now>=old.tick&&now-old.tick<4)return old.objects;
        var list=new ArrayList<Entity>();
        for(var e:level.getAllEntities())
            if(e instanceof Jet||e instanceof Missile||e instanceof Kab500||e instanceof Drone||e instanceof VehicleRound||e instanceof Vehicle h&&h.rotor())list.add(e);
        skies.put(level,new Sky(now,list));
        return list;
    }
    static byte kind(Entity e){
        return e instanceof Jet j?(byte)j.variant:e instanceof Missile m?(byte)(20+m.weapon.ordinal()):e instanceof Kab500?BOMB:e instanceof Drone?DRONE:e instanceof Vehicle?ROTOR:ROCKET;
    }
    static Vec3 center(Entity e){
        return e instanceof Missile m?m.track():e instanceof Jet?e.position().add(0,Jet.AXIS,0):e.getBoundingBox().getCenter();
    }
    static Vec3 motion(Entity e){
        if(e instanceof Jet j){var f=j.flight.velocity;return new Vec3(f.x,f.y,f.z);}
        return e.getDeltaMovement();
    }
    /** Share of the full radar range at which this target shows up. */
    private double signature(Entity e){
        if(e instanceof Jet j)return j.variant!=FlightBlocks.F22||j.systems.bay.visible(v.getX()-j.getX(),v.getZ()-j.getZ())?1:.34;
        if(e instanceof Drone)return .45;
        return e instanceof Missile m&&m.weapon.cruise()?.62:.70;
    }
    private boolean flying(Entity e){
        if(!e.isAlive())return false;
        if(e instanceof Jet j)return !j.onGround();
        if(e instanceof Missile m)return !m.practice()&&!m.weapon.station();
        if(e instanceof Drone d)return d.running()&&!d.onGround();
        if(e instanceof Vehicle h)return h!=v&&h.isVehicle()&&!h.onGround();
        return true;
    }
    Vec3 antenna(){return v.position().add(0,spec==PANTSIR?4.8:spec==TOR?4.7:spec==DOME?4.4:3.6,0);}
    /** Hills hide low targets. Columns that are not loaded count as open sky. */
    static boolean open(ServerLevel level,Vec3 from,Vec3 to){
        Vec3 d=to.subtract(from);
        double flat=d.horizontalDistance();
        // Fine steps around both ends, one per chunk on the long way between them.
        for(double s=5;s<flat;s+=s<400||flat-s<400?5:16){
            Vec3 p=from.add(d.scale(s/flat));
            int x=Mth.floor(p.x),z=Mth.floor(p.z);
            var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);
            if(chunk!=null&&chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15)>=p.y)return false;
        }
        return true;
    }
    private void scan(ServerLevel level){
        tracks.clear();
        Vec3 eye=antenna();
        for(var e:sky(level)){
            if(e.level()!=level||!flying(e))continue;
            Vec3 at=center(e);
            double d=at.distanceTo(eye);
            if(d>spec.radar*signature(e)||!open(level,eye,at))continue;
            add(e,at,0);
        }
        if(spec.tubes>0)for(var other:level.getEntitiesOfClass(Vehicle.class,v.getBoundingBox().inflate(64),o->o!=v&&o.air!=null&&o.armed()&&o.friendly(v)))
            for(var t:other.air.tracks.values())
                if((t.flags&REMOTE)==0&&!tracks.containsKey(t.id)&&level.getEntity(t.id) instanceof Entity e)add(e,center(e),REMOTE);
    }
    private void add(Entity e,Vec3 at,int flags){
        if(friend(e))flags|=FRIEND;
        else if(hostile(e))flags|=HOSTILE;
        var round=flights.get(e.getUUID());
        if(round!=null&&!round.isRemoved()&&!round.lost())flags|=ENGAGED;
        tracks.put(e.getId(),new Track(e.getId(),kind(e),(byte)flags,at,motion(e)));
    }

    // ---- Friend or foe

    private Player player(UUID id){return id==null?null:v.level().getPlayerByUUID(id);}
    private Player crew(Entity e){
        if(e instanceof Missile m)return player(m.pilot());
        if(e instanceof Kab500)return e.getPersistentData().hasUUID("FlightBlocksPilot")?player(e.getPersistentData().getUUID("FlightBlocksPilot")):null;
        if(e instanceof Drone d)return player(d.pilot());
        if(e instanceof VehicleRound r)return r.getOwner() instanceof Player p?p:null;
        return e.getFirstPassenger() instanceof Player p?p:null;
    }
    boolean friend(Entity e){
        if(e.getTags().contains("flightblocks:iff_enemy"))return false;
        if(e.getTags().contains("flightblocks:iff_friend")||e.isAlliedTo(v))return true;
        var owner=player(v.owner());
        var crew=crew(e);
        if(crew!=null&&(crew.getUUID().equals(v.owner())||crew.isAlliedTo(v)||owner!=null&&crew.isAlliedTo(owner)))return true;
        return owner!=null&&e.isAlliedTo(owner);
    }
    /** Certain enough for automatic fire. Everything else needs an order from the crew. */
    boolean hostile(Entity e){
        if(friend(e))return false;
        if(e.getTags().contains("flightblocks:iff_enemy")||e instanceof Jet j&&j.bot!=null)return true;
        if(e instanceof Missile||e instanceof Kab500||e instanceof VehicleRound)return true;
        var owner=player(v.owner());
        var crew=crew(e);
        return (v.getTeam()!=null||owner!=null&&owner.getTeam()!=null)&&(e.getTeam()!=null||crew!=null&&crew.getTeam()!=null);
    }

    // ---- Fire control

    private double danger(Track t){
        Vec3 d=v.position().subtract(t.pos);
        double range=Math.max(1,d.length()),closing=t.motion.dot(d.scale(1/range));
        double time=range/Math.max(.8,closing+1.2);
        return time*(t.missile()?.45:t.kind==DRONE?.8:1);
    }
    boolean inZone(Track t){
        double d=t.pos.distanceTo(v.position());
        return d<=spec.reach&&d>=spec.near||spec.guns>0&&d<=spec.guns;
    }
    private void choose(){
        boolean keep=tracks.containsKey(v.target())&&!tracks.get(v.target()).friend();
        if(!keep)v.target(-1);
        if(v.fireMode()==0||keep&&v.fireMode()==1)return;
        Track best=null;
        double least=Double.MAX_VALUE;
        for(var t:tracks.values()){
            if(!t.hostile()||spec.tubes>0&&!inZone(t))continue;
            double score=danger(t)*(t.engaged()?3:1)*(t.id==v.target()?.8:1);
            if(score<least){least=score;best=t;}
        }
        if(best!=null&&best.id!=v.target()){v.target(best.id);FleetAudio.play(v,"contact",.38f);}
        else if(best==null&&v.fireMode()==2)v.target(-1);
    }
    void pick(int id){
        var t=tracks.get(id);
        if(!v.armed()||t==null||t.friend())return;
        if(v.fireMode()==2)v.setFireMode(0);
        v.target(id);
        FleetAudio.play(v,"contact",.38f);
    }

    void tick(ServerLevel level){
        if(cooldown>0)cooldown--;
        if(spec==TOR)hatches();
        flights.values().removeIf(m->m.isRemoved()||m.lost());
        boolean live=v.armed();
        if(!live){
            if(!tracks.isEmpty()){tracks.clear();publish();}
            v.target(-1);
            turn(spec==PANTSIR&&!v.deploying()?180:0,spec==BUK?spec.rest:0);
        }else{
            if((v.tickCount+v.getId())%5==0){
                scan(level);
                if(spec.tubes>0)choose();
                else if(!tracks.containsKey(v.target()))v.target(-1);
                publish();
                if(level.getEntity(v.target()) instanceof Jet jet)
                    jet.systems.scope.ping(v.getX()-jet.getX(),v.getZ()-jet.getZ(),jet.getYRot(),false);
            }
            if(spec.tubes>0)engage(level);
        }
        if(cannon!=null)cannon.tick(level);
        trigger=false;
    }
    /** The covers of the Tor stand open while it has a target and close again once the sky is clear. */
    void open(int ticks){v.cells(true);cells=Math.max(cells,ticks);}
    private void hatches(){
        boolean want=v.armed()&&v.target()>=0&&v.rounds()>0;
        if(want!=v.cells()&&(want||cells--<=0)){v.cells(want);FleetAudio.play(v,want?"door_open":"door_close",.5f);cells=0;}
        if(want)cells=Math.min(60,cells+1);
    }
    private void engage(ServerLevel level){
        Entity target=level.getEntity(v.target());
        ServerPlayer gunner=v.gunner() instanceof ServerPlayer p?p:null;
        boolean guns=false,shoot=trigger&&gunner!=null;
        if(target!=null&&sees(target.getId())){
            Vec3 at=center(target),motion=motion(target),from=v.mount();
            double d=at.distanceTo(from);
            boolean auto=v.fireMode()==2;
            var round=flights.get(target.getUUID());
            boolean covered=round!=null;
            boolean missiles=v.rounds()>0&&d>=spec.near&&d<=spec.reach;
            // Shells are cheap: use them on whatever slips inside, and on drones.
            guns=spec.guns>0&&d<=spec.guns&&v.shells()>0&&(shoot||auto&&(!missiles||target instanceof Drone||covered||d<60));
            Vec3 aim=guns?Autocannon.lead(from,at,motion):at.add(motion.scale(Math.min(12,d/20)));
            boolean ready=aim(from,aim);
            if(auto&&missiles&&!covered&&ready&&!guns)launch(target,null);
            if(guns&&ready)burst(level);
        }else if(shoot){
            // Without a track the guns follow the eyes of the gunner.
            Vec3 look=gunner.getLookAngle();
            if(aim(v.mount(),v.mount().add(look.scale(60)))&&v.shells()>0)burst(level);
        }else turn(0,spec==BUK?spec.rest:spec==PANTSIR?9:0);
    }
    private boolean aim(Vec3 from,Vec3 point){
        Vec3 d=point.subtract(from);
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z)),pitch=(float)Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()));
        float side=Mth.wrapDegrees(yaw-v.getYRot());
        if(spec==TOR){
            // Rounds leave straight up. The turret only has to face the target.
            turn(side,0);
            return Math.abs(Mth.wrapDegrees(side-v.turretYaw()))<20;
        }
        float up=Mth.clamp(pitch,spec==BUK?12:0,spec==BUK?70:75);
        turn(side,up);
        return Math.abs(Mth.wrapDegrees(side-v.turretYaw()))<(spec==BUK?9:3.2)&&Math.abs(up-v.turretPitch())<(spec==BUK?12:3.2);
    }
    private float yawRate,pitchRate,lastYaw,lastPitch;
    /** Speed of a heavy drive on its way over the rest: it starts and stops softly and never overshoots. */
    static float drive(float rate,float rest,float top){
        // The speed from which steps of the same size bring it to a halt just there.
        float push=top*.20f,way=Math.abs(rest),want=Math.min(top,push*((float)Math.sqrt(.25f+2*way/push)-.5f));
        want=Math.min(want,way)*Math.signum(rest);
        float next=Mth.clamp(want,rate-push,rate+push);
        return Math.abs(next)>Math.abs(rest)&&next*rest>=0?rest:next;
    }
    private void turn(float yaw,float pitch){
        if(spec.slew==0)return;
        float slew=v.armed()?spec.slew:spec.slew*.42f;
        // A mark that moves is followed at its own speed, the drive only closes the gap.
        float side=Mth.wrapDegrees(yaw-lastYaw),up=pitch-lastPitch;
        if(Math.abs(side)>slew*.8f)side=0;
        if(Math.abs(up)>slew*.5f)up=0;
        lastYaw=yaw;lastPitch=pitch;
        yawRate=Mth.clamp(side+drive(yawRate-side,Mth.wrapDegrees(yaw-v.turretYaw()-side),slew),-slew,slew);
        pitchRate=Mth.clamp(up+drive(pitchRate-up,pitch-v.turretPitch()-up,slew*.7f),-slew*.7f,slew*.7f);
        v.turret(Mth.wrapDegrees(v.turretYaw()+yawRate),v.turretPitch()+pitchRate);
    }
    private void burst(ServerLevel level){
        for(int side=-1;side<=1&&v.shells()>0;side+=2){
            v.shells(v.shells()-2);
            cannon.fire(level,v.local(Vehicle.muzzle(side)),v.aimDirection());
        }
        level.broadcastEntityEvent(v,Vehicle.GUN);
    }
    /** Order from the crew. Returns what kept the round in its tube, or null after a launch. */
    String launch(Entity target,ServerPlayer gunner){
        if(!v.armed()||spec.round==null)return "off";
        if(v.rounds()<=0)return "empty";
        if(cooldown>0)return "wait";
        if(target==null||!sees(target.getId()))return "no_target";
        if(friend(target))return "friend";
        double d=center(target).distanceTo(v.mount());
        if(d>spec.reach)return "far";
        if(d<spec.near)return "near";
        if(flights.size()>=spec.channels)return "busy";
        Vec3 delta=center(target).subtract(v.mount()).normalize(),axis=v.aimDirection();
        if(spec==TOR?!aim(v.mount(),center(target))||cells<12:axis.dot(delta)<.86)return "slewing";
        int tube=v.rounds()-1;
        if(spec==TOR)axis=axis.multiply(1,0,1).normalize().scale(.10).add(0,1,0).normalize();
        Vec3 at=spec==TOR?v.local(Vehicle.cell(tube).add(0,.35,0)):spec==BUK?v.local(new Vec3((tube-1.5)*.62,.35,2.2)):v.local(Vehicle.tube(tube,1.35));
        var m=Missile.launch(v,spec.round,at,axis,target,gunner);
        if(m==null)return "wait";
        flights.put(target.getUUID(),m);
        v.launched();
        cooldown=spec.gap;
        // The motor is heard from the round itself. Only the gas charge of the Tor belongs to the vehicle.
        if(spec==TOR)FleetAudio.station(v,FleetAudio.EJECT);
        return null;
    }
    private void publish(){
        for(var rider:v.getPassengers())if(rider instanceof ServerPlayer p)
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new Fleet.Air(v.getId(),List.copyOf(tracks.values())));
    }
}
