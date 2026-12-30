package flightblocks;

import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundSource;

final class FleetAudio {
    static final byte STOP=0,RUN=1,LAUNCH=2,EJECT=3,HIT=4;
    static final int RANGE=300;
    // OpenAL already supplies linear distance attenuation up to RANGE.
    static float trim(double d){
        return d>=RANGE?0f:(float)(.28+.72*Math.pow(1-Math.max(0,d)/RANGE,1.3));
    }
    static void station(Vehicle source,byte cue){
        if(!(source.level() instanceof ServerLevel level)||source.isSilent()&&cue!=STOP)return;
        var packet=new Fleet.Signal(source.getId(),source.position(),cue);
        for(var player:level.players()){
            if(player.distanceToSqr(source)<RANGE*RANGE)
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,packet);
        }
    }

    static final String[] PROFILES="buk panther truck field heli kvn mavic lancet wing shahed".split(" ");
    static final String[] STATES="idle drive far start stop".split(" ");
    static final String[] CUES=("launch eject radar_run track wheel air rocket cruise shell deploy fold reload door_open door_close brake radar_on radar_off "+
        "contact alarm metal tear hull cab dirt flyby whistle approach forest open inside urban").split(" ");
    static final String[] IMPULSES="buk tank truck gun rocket burst heavy debris intercept".split(" ");
    static String state(String profile,String mode){
        return profile+(mode.equals("far")&&(profile.equals("truck")||profile.equals("buk"))?"_motor_far":"_"+mode);
    }
    static void register(java.util.function.Consumer<String> add){
        for(String profile:PROFILES)for(String state:STATES)add.accept("fleet_"+state(profile,state));
        for(String cue:CUES)add.accept("fleet_"+cue);
        for(String impulse:IMPULSES)for(String distance:new String[]{"close","mid","far"})
            add.accept("fleet_"+impulse+"_"+distance);
    }
    static String profile(Entity e){
        if(e instanceof Vehicle v)return v.rotor()?"heli":v.buk()?"buk":
            v.tor()?"buk":v.model.startsWith("iskander")||v.pantsir()?"truck":v.model.equals("d30")?"field":"panther";
        Drone d=(Drone)e;
        return d.isKvn()?"kvn":switch(d.model){
            case "mavic_3t"->"mavic";
            case "lancet"->"lancet";
            case "molniya_2"->"wing";
            default->"shahed";
        };
    }
    static void play(Entity entity,String cue,float gain){
        if(entity.level().isClientSide)return;
        entity.playSound(FlightBlocks.AUDIO.get("fleet_"+cue).get(),gain,1);
    }
    static String range(double blocks){return blocks<15?"_close":blocks<36?"_mid":"_far";}
    static void impulse(Entity e,String cue){
        if(!(e.level() instanceof ServerLevel level)||e.isSilent())return;
        for(var player:level.players()){
            double distance=e.distanceTo(player);
            if(distance>72)continue;
            var effect=FlightBlocks.AUDIO.get("fleet_"+cue+range(distance)).get();
            var event=BuiltInRegistries.SOUND_EVENT.wrapAsHolder(effect);
            player.connection.send(new ClientboundSoundPacket(event,SoundSource.NEUTRAL,
                e.getX(),e.getY(),e.getZ(),.83f,1,level.random.nextLong()));
        }
    }
}
