package flightblocks;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import com.google.gson.GsonBuilder;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.*;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.*;
import org.joml.Vector3f;

public final class HingeCheck {
    public static void main(String[] args) throws Exception {
        var gson = new GsonBuilder().registerTypeAdapter(CubesItem.class, new CubesItem.Deserializer()).create();
        for (String file : args) {
            var pojo = gson.fromJson(Files.readString(Path.of(file)), BedrockModelPOJO.class);
            var baked = BakedBedrockModel.bake(pojo, BakerOptions.defaults().withPreservedBoneRegexes(Set.of("^move_.*", "^dummy_.*")));
            var model = baked.createInstance();
            var m = new FlightMotion();
            for (int i = 0; i <= 160; i++) {
                float t = i / 160f;
                for (int dir : new int[]{-1, 1}) {
                    model.resetPose();
                    m.fold = m.brake = m.flaps = t;
                    m.turn = dir * (1f - t);
                    AirframePose.apply(model::getBone, m, t);
                    for (var c : baked.chunks()) {
                        if (c.isRootAttached()) continue;
                        var bone = model.getBone(c.attachBoneIndex());
                        String key = bone.name();
                        if (!key.matches("move_fb_(fold|sweep|ail|flap|rudder)_[lr]|move_fb_brake")) continue;
                        var transform = model.getGlobalTransform(bone.index());
                        var vertices = c.vertices().positions();
                        for (int j = 0; j < vertices.length; j += 3) {
                            var v = new Vector3f(vertices[j], vertices[j+1], vertices[j+2]).mulPosition(transform).mul(16);
                            assert v.isFinite();
                            if (key.contains("fold") || key.contains("ail") && file.contains("su_33"))
                                assert Math.abs(v.x) >= 93.999f : key + " " + t + v;
                            if (key.contains("sweep") || file.contains("su_24m") && !key.contains("rudder") && !key.contains("brake"))
                                assert Math.abs(v.x) >= 40.959f : key + " " + t + v;
                            if (!key.contains("fold") && !key.contains("sweep")) {
                                float dz = v.z - 16 * bone.definition().pivotZ();
                                assert dz >= -.001f : key + " " + t + v;
                                if (key.endsWith("brake")) assert dz <= 25.001f : key + " " + t + v;
                            }
                        }
                    }
                }
            }
            System.out.println("Hinge planes OK: " + file);
        }
    }
}
