package flightblocks;
import java.nio.file.*;
import java.util.Set;
import com.google.gson.GsonBuilder;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.*;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.*;

public class Wings {
 public static void main(String[] args)throws Exception{
    var gson=new GsonBuilder().registerTypeAdapter(CubesItem.class,new CubesItem.Deserializer()).create();
    var pojo=gson.fromJson(Files.readString(Path.of(args[0])),BedrockModelPOJO.class);
    var model=BakedBedrockModel.bake(pojo,BakerOptions.defaults().withPreservedBoneRegexes(Set.of("^move_.*","flare")));
    var instance=model.createInstance();
    for(int s:new int[]{-1,1}){
        var b=instance.getBone("move_panel_"+s);
        assert b!=null;
        System.out.println(gson.toJson(b).substring(0,Math.min(260,gson.toJson(b).length())));
    }
    assert StormMotion.swing(5)==0 && StormMotion.swing(27)==StormMotion.swing(200);
    for(int i=1;i<=200;i++)assert StormMotion.swing(i)>=StormMotion.swing(i-1);
    var clock=new StormMotion(1000,0);
    var samples=new java.util.ArrayList<Double>();
    float last=0;
    for(int i=0;i<150;i++){
        float a=StormMotion.swing(clock.age(1000+i/3,(i%3)/3f));
        assert a>=last && a-last<.03;
        samples.add(Math.toDegrees(a));last=a;
    }
    assert StormMotion.swing(5.1f)<.00001 && StormMotion.swing(27)-StormMotion.swing(26.9f)<.00001;
    Files.writeString(Path.of("curve.json"),gson.toJson(samples));
    var parts=new java.util.ArrayList<Object>();
    for(var c:model.chunks()){
        String key=c.isRootAttached()?"root":model.bones()[c.attachBoneIndex()].name();
        parts.add(java.util.List.of(key,c.vertices(),c.quads()));
    }
    Files.writeString(Path.of("storm.baked"),gson.toJson(parts));
 }
}
