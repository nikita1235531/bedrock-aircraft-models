package flightblocks;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Game balance of one missile, in blocks, ticks and degrees. The bundled files in
 * data/flightblocks/missile are the defaults. A data pack may replace any of them.
 */
record MissileProfile(Mode mode,int ignition,int burn,double thrust,double top,double sustain,double turn,
                      double loft,double flareResistance,double chaffResistance,
                      double height,float power,double penetration,double clearance,int range,Traits traits) {
    enum Mode { AIR, DIRECT, HIGH, CRUISE }
    /**
     * What sets one round apart from the next.
     * vector: share of the full turn rate the jet vanes keep at any speed while the motor burns.
     * grip: share of the angle between nose and path that closes in one tick. Heavy rounds slide through a turn.
     * stage, boost, gap: ticks of the first stage, its thrust against the average, and the pause before the second one.
     * reserve: share of the ramjet speed held until the target is near.
     * hunt: degrees of swing of a round that rides a beam. weave: degrees of evasive snaking on the last leg.
     * dive: angle of the final dive of a cruise missile. hump: degrees above the line of sight before it.
     */
    record Traits(double vector,double grip,int stage,double boost,int gap,double reserve,double hunt,double weave,double dive,double hump){}

    private static final Map<Weapon,MissileProfile> DEFAULTS=new EnumMap<>(Weapon.class);
    private static volatile Map<Weapon,MissileProfile> active;
    static {
        for(Weapon w:Weapon.values()){
            if(w==Weapon.KAB500)continue;
            try(var in=MissileProfile.class.getResourceAsStream("/data/flightblocks/missile/"+w.id+".json")){
                if(in==null)throw new FileNotFoundException(w.id);
                DEFAULTS.put(w,parse(w,JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject()));
            }catch(IOException ex){throw new UncheckedIOException(ex);}
        }
        active=DEFAULTS;
    }
    static MissileProfile of(Weapon w){return active.get(w);} // null for the unpowered bomb
    boolean air(){return mode==Mode.AIR;}
    /** Turbojets keep running after the short start-up smoke. Solid motors do not. */
    boolean jet(){return mode==Mode.CRUISE;}
    int smokeTicks(){return burn;}
    /** The pause between two stages: no flame, no smoke. */
    boolean pause(int lit){return traits.gap()>0&&lit>=traits.stage()&&lit<traits.stage()+traits.gap();}
    boolean burning(int lit){return lit>=0&&(jet()||sustain>0||lit<burn);}

    static MissileProfile parse(Weapon w,JsonObject o){
        var known=Set.of("mode","ignition","burn","thrust","top","sustain","turn","loft","flare_resistance",
            "chaff_resistance","height","power","penetration","clearance","range",
            "vector","grip","stage","boost","gap","reserve","hunt","weave","dive","hump");
        for(String key:o.keySet())if(!known.contains(key))throw new JsonParseException("Unknown key "+key);
        Mode mode=Mode.valueOf(o.get("mode").getAsString().toUpperCase(Locale.ROOT));
        if((mode==Mode.AIR)==w.ground())throw new JsonParseException("Mode does not fit "+w.id);
        return new MissileProfile(mode,
            (int)number(o,"ignition",3,0,60),(int)number(o,"burn",60,1,1200),
            number(o,"thrust",.4,.01,4),number(o,"top",8,1,12),number(o,"sustain",0,0,12),number(o,"turn",8,.5,30),
            number(o,"loft",0,0,30),number(o,"flare_resistance",0,0,1),number(o,"chaff_resistance",0,0,1),
            number(o,"height",0,0,200),(float)number(o,"power",4,0,12),
            number(o,"penetration",0,0,8),number(o,"clearance",25,0,200),(int)number(o,"range",0,0,6000),
            new Traits(number(o,"vector",0,0,1),number(o,"grip",.9,.3,1),(int)number(o,"stage",0,0,400),number(o,"boost",1,1,3),
                (int)number(o,"gap",0,0,20),number(o,"reserve",1,.5,1),number(o,"hunt",0,0,4),number(o,"weave",0,0,20),
                number(o,"dive",43,10,70),number(o,"hump",0,0,20)));
    }
    private static double number(JsonObject o,String key,double fallback,double min,double max){
        double value=o.has(key)?o.get(key).getAsDouble():fallback;
        if(!(value>=min&&value<=max))throw new JsonParseException(key+" must be between "+min+" and "+max);
        return value;
    }

    @EventBusSubscriber(modid="flightblocks")
    static final class Reload extends SimpleJsonResourceReloadListener {
        Reload(){super(new Gson(),"missile");}
        @SubscribeEvent public static void register(AddReloadListenerEvent event){event.addListener(new Reload());}
        @Override protected void apply(Map<ResourceLocation,JsonElement> files,ResourceManager manager,ProfilerFiller profiler){
            var next=new EnumMap<>(DEFAULTS);
            for(Weapon w:DEFAULTS.keySet()){
                var file=files.get(FlightBlocks.id(w.id));
                if(file==null)continue;
                try{next.put(w,parse(w,file.getAsJsonObject()));}
                catch(RuntimeException ex){
                    // One bad file must not disarm the other missiles.
                    System.getLogger("flightblocks").log(System.Logger.Level.WARNING,"Missile "+w.id+": "+ex.getMessage());
                }
            }
            active=next;
        }
    }
}
