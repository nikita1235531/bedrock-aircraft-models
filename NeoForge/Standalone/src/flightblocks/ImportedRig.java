package flightblocks;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.joml.Quaternionf;

/** Blockbench gear_up rotation tracks, shared by rendering and block contacts. */
final class ImportedRig {
    private static final Map<String,Map<String,float[][]>> CACHE=new ConcurrentHashMap<>();

    static Map<String,float[][]> tracks(String id){
        return CACHE.computeIfAbsent(id.replace("_ua",""),ImportedRig::load);
    }

    private static Map<String,float[][]> load(String model){
        String path="/assets/flightblocks/aircraft/"+model+".gear.json";
        try(var in=ImportedRig.class.getResourceAsStream(path)){
            if(in==null)return Map.of();
            var type=new TypeToken<Map<String,float[][]>>(){};
            return new Gson().fromJson(new InputStreamReader(in,StandardCharsets.UTF_8),type);
        }catch(IOException e){throw new UncheckedIOException(path,e);}
    }

    static Quaternionf pose(String id,String bone,float retract){
        var keys=tracks(id).get(bone);
        int i=0;
        while(i+1<keys.length && retract>=keys[i+1][0])i++;
        var a=keys[i];
        var b=keys[Math.min(i+1,keys.length-1)];
        float t=a==b?0:Math.max(0,(retract-a[0])/(b[0]-a[0]));
        float rad=(float)(Math.PI/180);
        // Blockbench animation channels invert X and Y relative to the baked rest pose.
        return new Quaternionf().rotationZYX(
             rad*(a[3]+t*(b[3]-a[3])),
            -rad*(a[2]+t*(b[2]-a[2])),
            -rad*(a[1]+t*(b[1]-a[1])));
    }
}
