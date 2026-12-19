package flightblocks;
import java.nio.file.*;
import java.util.Set;
import com.google.gson.GsonBuilder;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.*;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.*;

public class Bake {
  public static void main(String[] args) throws Exception {
    var gson=new GsonBuilder().registerTypeAdapter(CubesItem.class,new CubesItem.Deserializer()).create();
    for(String file:args) {
      var pojo=gson.fromJson(Files.readString(Path.of(file)),BedrockModelPOJO.class);
      var model=BakedBedrockModel.bake(pojo,BakerOptions.defaults().withPreservedBoneRegexes(
          Set.of(".*")));
        var geometry=new java.util.ArrayList<Object>();
        for(var c:model.chunks()){
          String part=c.isRootAttached()?"root":model.bones()[c.attachBoneIndex()].name();
          geometry.add(java.util.List.of(part,c.vertices(),c.quads()));
        }
        Files.writeString(Path.of(Path.of(file).getFileName()+".parts"),gson.toJson(geometry));
    }
  }
}
