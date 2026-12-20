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
            for(float end:new float[]{0,1}){
                m.gear=end;
                model.resetPose();
                AirframePose.apply(model::getBone,m,0);
                for(String suffix:new String[]{"l","r"})for(int leg=-1;leg<=1;leg++)
                    assert !model.getBone("move_fb_door_"+leg+"_"+suffix).visible;
            }
            model.resetPose();
            m.gear=.5f;
            m.flex=.021f;
            m.flame=1;
            AirframePose.apply(model::getBone,m,.65f);
            for(String suffix:new String[]{"l","r"}){
                var tip=model.getBone("move_fb_tip_"+suffix);
                var nozzle=model.getBone("move_fb_nozzle_"+suffix);
                var p=nozzle.definition();
                var axis=new Vector3f(p.pivotX(),p.pivotY(),p.pivotZ());
                var tr=model.getGlobalTransform(nozzle.index());
                assert new Vector3f(axis).mulPosition(tr).distance(axis)<.00001f;
                assert new Vector3f(axis).add(.5f,0,0).mulPosition(tr).distance(axis)>.54f;
                var point=new Vector3f(suffix.equals("l")?-6:6,2.7f,3);
                assert point.mulPosition(model.getGlobalTransform(tip.index())).y>2.72f;
                for(int i=-1;i<=1;i++){
                    var door=model.getBone("move_fb_door_"+i+"_"+suffix);
                    assert door.visible;
                    var hinge=door.definition();
                    var edge=new Vector3f(hinge.pivotX()+(suffix.equals("l")?.2f:-.2f),hinge.pivotY(),hinge.pivotZ());
                    assert edge.mulPosition(model.getGlobalTransform(door.index())).y<hinge.pivotY()-.17f;
                }
            }
            model.resetPose();
            m=new FlightMotion();
            var hood=model.getBone("move_fb_canopy");
            var pane=model.getBone("move_fb_glass");
            if (Files.readString(Path.of(file)).contains("move_fb_eye")) {
                var eye=model.getBone("move_fb_eye").definition();
                assert eye.pivotX()>0 && eye.pivotY()<3.91f && eye.pivotZ()<0;
            }
            int glassVertices=0;
            for(var chunk:baked.chunks()){
                if(chunk.attachBoneIndex()!=pane.index())continue;
                assert chunk.quads().positions().length==0;
                var vertices=chunk.vertices();
                glassVertices+=vertices.positions().length/3;
                for(float uv:vertices.uvs())assert uv>=0 && uv<=1;
                for(float n:vertices.normals())assert Float.isFinite(n);
            }
            assert glassVertices>0;
            var pivot=hood.definition();
            var hinge=new Vector3f(pivot.pivotX(),pivot.pivotY(),pivot.pivotZ());
            float lastY=-Float.MAX_VALUE;
            for(int step=0;step<=24;step++){
                hood.rotation.rotationX(.79f*FlightMotion.ease(step/24f));
                var transform=model.getGlobalTransform(pane.index());
                assert transform.equals(model.getGlobalTransform(hood.index()),.00001f);
                assert new Vector3f(hinge).mulPosition(transform).distance(hinge)<.00001f;
                var front=new Vector3f(hinge).add(0,-.6f,-2).mulPosition(transform);
                assert front.y>=lastY;
                lastY=front.y;
            }
            hood.rotation.identity();
            // End strips follow the wing throughout folding and sweep, independently of controls.
            float limit = (file.contains("su_33") || file.contains("su_30") || file.contains("su_34")) ? 116.4f : file.contains("su_24m") ? 141.05f : 90.5f;
            for (String side : new String[]{"l","r"}) {
                var tip = model.getBone("move_fb_tip_"+side);
                var ail = model.getBone("move_fb_ail_"+side);
                var flap = model.getBone("move_fb_flap_"+side);
                int seen = 0;
                for (var c : baked.chunks()) {
                    int id = c.attachBoneIndex();
                    if (id!=ail.index() && id!=flap.index() && id!=tip.index()) continue;
                    seen |= id==tip.index()?1:id==ail.index()?2:4;
                    var xyz = c.vertices().positions();
                    for(int j=0;j<xyz.length;j+=3) {
                        float x = Math.abs(xyz[j]*16);
                        assert id==tip.index() ? x>=limit-.001f : x<=limit+.001f : x;
                    }
                }
                assert seen==7;
                for(int step=0;step<=20;step++) {
                    float t=step/20f;
                    for(int direction : new int[]{-1,0,1}) {
                        model.resetPose();
                        m.fold=file.contains("su_33")?t:0;
                        m.turn=m.aileron=direction;
                        m.flaps=Math.abs(direction);
                        AirframePose.apply(model::getBone,m,t);
                        var expected = model.getBone("move_fb_fold_"+side);
                        if(expected==null)expected=model.getBone("move_fb_sweep_"+side);
                        var actual=model.getGlobalTransform(tip.index());
                        assert expected==null ? actual.equals(new org.joml.Matrix4f(),.00001f)
                            : actual.equals(model.getGlobalTransform(expected.index()),.00001f);
                    }
                }
            }
            for (int i = 0; i <= 160; i++) {
                float t = i / 160f;
                for (int dir : new int[]{-1, 1}) {
                    model.resetPose();
                    m.fold=file.contains("su_33")?t:0;
                    m.brake=m.flaps=t;
                    m.pitch=dir;
                    m.turn = m.aileron = dir * (1f - t);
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
                            if (key.contains("fold") || key.contains("ail") && (file.contains("su_33") || file.contains("su_30") || file.contains("su_34")))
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
            // A separating plane covers triangle interiors as well as vertices.
            // Test the whole stabilator travel against the fully open nozzle.
            if (file.contains("su_33") || file.contains("su_34")) {
                for (String side : new String[]{"l","r"}) {
                    int tail = model.getBone("move_fb_tail_"+side).index();
                    int rim = model.getBone("move_fb_nozzle_"+side).index();
                    float sign = side.equals("l") ? -1 : 1;
                    float maxRim = -Float.MAX_VALUE, minTail = Float.MAX_VALUE;
                    for (int step=0; step<=80; step++) {
                        model.resetPose();
                        m.pitch = step/40f-1;
                        m.turn = m.aileron = sign*m.pitch;
                        m.flame = 1;
                        AirframePose.apply(model::getBone,m,0);
                        for (var c : baked.chunks()) {
                            int index=c.attachBoneIndex();
                            if (index!=tail && index!=rim) continue;
                            var tr=model.getGlobalTransform(index);
                            for (float[] xyz : new float[][]{c.vertices().positions(),c.quads().positions()}) {
                                for (int k=0;k<xyz.length;k+=3) {
                                    var v=new Vector3f(xyz[k],xyz[k+1],xyz[k+2]).mulPosition(tr);
                                    float offset=16*(sign*v.x-.195f*v.z);
                                    if (index==rim) maxRim=Math.max(maxRim,offset);
                                    else minTail=Math.min(minTail,offset);
                                }
                            }
                        }
                    }
                    float gap=minTail-maxRim;
                    assert Float.isFinite(gap) && gap>.5f : side+" tail clearance "+gap;
                    System.out.println(file+" "+side+" tail clearance "+gap+" px");
                }
            }
            System.out.println("Hinge planes OK: " + file);
        }
    }
}
