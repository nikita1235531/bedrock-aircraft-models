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
    for (String name : new String[]{"move_tail_upper", "move_tail_lower"}) {
        var tail = instance.getBone(name);
        assert tail != null : name;
        StormRenderer.poseModel(instance::getBone, 0);
        var stowed = new org.joml.Vector3f(1, 1, 2).mulPosition(instance.getGlobalTransform(tail.index()));
        StormRenderer.poseModel(instance::getBone, 17);
        var deployed = new org.joml.Vector3f(1, 1, 2).mulPosition(instance.getGlobalTransform(tail.index()));
        assert stowed.distance(new org.joml.Vector3f(.55f, .55f, 2)) < .001f : stowed;
        assert deployed.distance(new org.joml.Vector3f(1, 1, 2)) < .001f : deployed;
    }
    for (int i = 0; i < 17; i++) {
        assert StormMotion.tailScale(i) <= StormMotion.tailScale(i + 1);
    }
    assert StormMotion.swing(40)==0 && StormMotion.swing(70)==StormMotion.swing(200);
    for(int i=1;i<=200;i++)assert StormMotion.swing(i)>=StormMotion.swing(i-1);
    assert StormMotion.pulse(0)==0 && StormMotion.pulse(6)==1 && StormMotion.pulse(12)==0;
    assert StormMotion.pulse(new StormMotion(100,30).age(100,.5f))==0;
    for(int i=0;i<=280;i++){
        float age=i/4f;
        for(var chunk:model.chunks()){
            if(chunk.isRootAttached())continue;
            var panel=instance.getBone(chunk.attachBoneIndex());
            if (!panel.name().startsWith("move_panel_")) continue;
            int side=panel.name().equals("move_panel_1")?1:-1;
            panel.rotation.rotationY(-side*StormMotion.swing(age));
            var transform=instance.getGlobalTransform(panel.index());
            var xyz=chunk.vertices().positions();
            assert xyz.length>0;
            for(int j=0;j<xyz.length;j+=3){
                var v=new org.joml.Vector3f(xyz[j],xyz[j+1],xyz[j+2]).mulPosition(transform).mul(16);
                assert v.isFinite() && Math.abs(v.x)<34 && Math.abs(v.y)<6 && v.z>-2.04f && v.z<38 : v;
            }
        }
    }
    var clock=new StormMotion(1000,0);
    var samples=new java.util.ArrayList<Double>();
    float last=0;
    for(int i=0;i<240;i++){
        float a=StormMotion.swing(clock.age(1000+i/3,(i%3)/3f));
        assert a>=last && a-last<.03;
        samples.add(Math.toDegrees(a));last=a;
    }
    assert StormMotion.swing(40.1f)<.00001 && StormMotion.swing(70)-StormMotion.swing(69.9f)<.00001;
    Files.writeString(Path.of("curve.json"),gson.toJson(samples));
    var parts=new java.util.ArrayList<Object>();
    for(var c:model.chunks()){
        String key=c.isRootAttached()?"root":model.bones()[c.attachBoneIndex()].name();
        parts.add(java.util.List.of(key,c.vertices(),c.quads()));
    }
    Files.writeString(Path.of("storm.baked"),gson.toJson(parts));
 }
}
