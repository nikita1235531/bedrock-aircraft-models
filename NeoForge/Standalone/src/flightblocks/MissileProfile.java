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
                      double height,float power,double penetration,double clearance) {
    enum Mode { AIR, DIRECT, HIGH, CRUISE }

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
    boolean burning(int lit){return lit>=0&&(jet()||sustain>0||lit<burn);}

    static MissileProfile parse(Weapon w,JsonObject o){
        var known=Set.of("mode","ignition","burn","thrust","top","sustain","turn","loft","flare_resistance",
            "chaff_resistance","height","power","penetration","clearance");
        for(String key:o.keySet())if(!known.contains(key))throw new JsonParseException("Unknown key "+key);
        Mode mode=Mode.valueOf(o.get("mode").getAsString().toUpperCase(Locale.ROOT));
        if((mode==Mode.AIR)==w.ground())throw new JsonParseException("Mode does not fit "+w.id);
        return new MissileProfile(mode,
            (int)number(o,"ignition",3,0,60),(int)number(o,"burn",60,1,1200),
            number(o,"thrust",.4,.01,4),number(o,"top",8,1,12),number(o,"sustain",0,0,12),number(o,"turn",8,.5,30),
            number(o,"loft",0,0,30),number(o,"flare_resistance",0,0,1),number(o,"chaff_resistance",0,0,1),
            number(o,"height",0,0,200),(float)number(o,"power",4,0,12),
            number(o,"penetration",0,0,8),number(o,"clearance",25,0,200));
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
