package flightblocks;
import java.nio.file.*;
import java.util.Set;
import com.google.gson.GsonBuilder;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.*;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.*;

public class Check {
  public static void main(String[] args) throws Exception {
    FlightMotion a = new FlightMotion();
    a.update(0,true,false,0,0,0);
    assert a.canopy==1 && a.flame==0 && a.gear==0 && a.sweep==0;
    for(int t=1;t<=90;t++){
      a.update(t,false,false,Math.min(1,t/20f),3,Throttle.MAX);
      if(t==12)assert Math.abs(a.canopy-.5f)<.001 && a.gear>.5f && a.gear<1;
    }
    assert a.flame==1 && a.canopy==0 && a.sweep==1 && a.gear==1;
    a.update(91,false,true,1,1,2);
    assert a.flame==0;
    for(int t=92;t<=160;t++)a.update(t,true,false,0,0,0);
    assert a.sweep==0 && a.canopy==1 && a.gear==0;
    System.out.println("Motion OK");
    var gson=new GsonBuilder().registerTypeAdapter(CubesItem.class,new CubesItem.Deserializer()).create();
    for(String file:args) {
      var pojo=gson.fromJson(Files.readString(Path.of(file)),BedrockModelPOJO.class);
      boolean clearance=Boolean.getBoolean("clearance");
      var model=BakedBedrockModel.bake(pojo,BakerOptions.defaults().withPreservedBoneRegexes(
          clearance ? Set.of(".*") : Set.of("^move_.*","^dummy_.*")));
      if(clearance){
        var geometry=new java.util.ArrayList<Object>();
        for(var c:model.chunks()){
          String part=c.isRootAttached()?"root":model.bones()[c.attachBoneIndex()].name();
          geometry.add(java.util.List.of(part,c.vertices(),c.quads()));
        }
        Files.writeString(Path.of(Path.of(file).getFileName()+".parts"),gson.toJson(geometry));
        continue;
      }
      if (Boolean.getBoolean("geometryOnly")) {
        var geometry = new java.util.ArrayList<Object>();
        for (var c : model.chunks()) {
          geometry.add(java.util.List.of("root", c.vertices(), c.quads()));
        }
        Files.writeString(Path.of(Path.of(file).getFileName()+".baked"), gson.toJson(geometry));
        continue;
      }
      var instance=model.createInstance();
      var wind=instance.getBone("move_fb_windscreen");
      if(wind!=null){
        var hood=instance.getBone("move_fb_canopy");
        var glass=instance.getBone("move_fb_glass");
        var h=hood.definition();
        var axis=new org.joml.Vector3f(h.pivotX(),h.pivotY(),h.pivotZ());
        var rest=new org.joml.Matrix4f(instance.getGlobalTransform(wind.index()));
        var motion=new FlightMotion();
        float last=-1;
        for(int i=0;i<=48;i++){
          motion.canopy=1-Math.abs(24-i)/24f;
          hood.rotation.identity().rotateX(motion.hoodAngle(file.contains("su_30")));
          var transform=instance.getGlobalTransform(glass.index());
          assert rest.equals(instance.getGlobalTransform(wind.index()),.00001f);
          assert new org.joml.Vector3f(axis).mulPosition(transform).distance(axis)<.00001f;
          var rim=new org.joml.Vector3f(0,55/16f,-92.07625f/16).mulPosition(transform);
          assert i<=24 ? rim.y>last : rim.y<last;
          if(i==48)assert Math.abs(rim.y-55/16f)<.00001f;
          last=rim.y;
        }
        hood.rotation.identity();
        System.out.println("Fixed windshield and hinge OK "+file);
      }

      if(!file.contains("projectile"))for(String key:new String[]{"gear_-1","gear_0","gear_1","fb_canopy","fb_glass","fb_jet_l","fb_jet_r","fb_sweep_l","fb_sweep_r"}) {
        if(key.contains("sweep") && !file.contains("su_24m"))continue;
        assert instance.getBone("move_"+key)!=null:key;
      }
      if (!file.contains("projectile")) {
        var seats = file.contains("su_24m") || file.contains("su_34") ? new String[]{"right","left"} : new String[]{"center"};
        for (String part : new String[]{"displays","ready","gear","warn"})
          assert instance.getBone("move_fb_"+part)!=null : part;
        for (int i=0;i<seats.length;i++) for(boolean stick:new boolean[]{true,false}){
          var part=instance.getBone("move_fb_"+(stick?"stick_":"power_")+seats[i]);
          for(int frame=0;frame<=60;frame++){
            float input=frame/30f-1;
            float power=(input+1)*.75f;
            part.rotation.identity();
            if(stick)part.rotation.rotateX(GripPose.pitch(input)).rotateZ(GripPose.turn(input));
            else part.rotation.rotateX(GripPose.throttle(power));
            var pivot=part.definition();
            if(seats.length==2){
              assert seats[i].equals(GripPose.controlSeat(i));
              assert Math.signum(pivot.pivotX())==Math.signum(GripPose.seatX(i));
            }
            var expected=new org.joml.Vector3f(0,stick?2.086f:1.59f,stick?.073f:0)
                .rotate(part.rotation).add(pivot.pivotX()*16,pivot.pivotY()*16,pivot.pivotZ()*16);
            var hand=GripPose.anchor(part,stick,instance.getGlobalTransform(part.index()));
            assert expected.distance(hand)<.01f : expected+" vs "+hand;
          }
          part.rotation.identity();
        }
        for (String seat : seats)
          for (String part : new String[]{"stick_"+seat,"power_"+seat,"pedal_"+seat+"-1","pedal_"+seat+"1"})
            assert instance.getBone("move_fb_"+part)!=null : part;
      }
        if(file.contains("su_34") && instance.getBone("move_fb_bogie_1")!=null){
          for(int side:new int[]{-1,1}){
            var leg=instance.getBone("move_gear_"+side);
            var beam=instance.getBone("move_fb_bogie_"+side);
            var front=instance.getBone("move_fb_wheel_"+side);
            var rear=instance.getBone("move_fb_aft_wheel_"+side);
            assert front!=null && rear!=null && beam!=null;
            for(int frame=0;frame<=60;frame++){
              float t=frame/60f;
              leg.rotation.identity().rotateX(-1.55f*t);
              leg.y=5.6f*t;
              beam.y=-.68f*(1-t);
              for(var tyre:new com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState[]{front,rear}){
                var p=tyre.definition();
                var center=new org.joml.Vector3f(p.pivotX(),p.pivotY(),p.pivotZ());
                var expected=new org.joml.Vector3f(center).mulPosition(instance.getGlobalTransform(beam.index()));
                tyre.rotation.identity().rotateX(frame*.4f);
                var actual=center.mulPosition(instance.getGlobalTransform(tyre.index()));
                assert expected.distance(actual)<.0001f : "wheel moved off axle: "+actual+" vs "+expected;
              }
            }
            leg.rotation.identity();
            front.rotation.identity();
            rear.rotation.identity();
            leg.y=beam.y=0;
          }
          System.out.println("Tandem gear OK");
        }
        if(instance.getBone("move_fb_hatch_0")!=null){
          var motion=new FlightMotion();
          boolean tandem=file.contains("su_30");
          for(int side=-1;side<=1;side++){
            var leg=instance.getBone("move_gear_"+side);
            var wheel=instance.getBone("move_fb_wheel_"+side);
            var door=instance.getBone("move_fb_hatch_"+side);
            assert leg!=null && wheel!=null && door!=null;
            for(int step=0;step<=200;step++){
              motion.gear=1-Math.abs(100-step)/100f;
              motion.wheel=step;
              leg.rotation.identity();
              wheel.rotation.identity();
              door.rotation.identity();
              FlankerGear.apply(leg,wheel,door,side,tandem,motion);
              assert leg.visible==wheel.visible;
              if(motion.gear<.7f)assert leg.visible && door.rotation.angle()<.001f;
              if(motion.gear>.7f)assert !leg.visible;
              var p=wheel.definition();
              var center=new org.joml.Vector3f(p.pivotX(),p.pivotY(),p.pivotZ());
              var axle=new org.joml.Vector3f(center).mulPosition(instance.getGlobalTransform(leg.index()));
              assert center.mulPosition(instance.getGlobalTransform(wheel.index())).distance(axle)<.0001f;
              if(step==100){
                assert Math.abs(Math.toDegrees(door.rotation.angle())-(side==0?102.5:117.5))<.01;
                if(side==0)assert tandem?leg.rotation.x>0:leg.rotation.x<0;
              }
            }
            wheel.rotation.identity();
          }
          if(!tandem){
            motion.fold=1;
            AirframePose.apply(instance::getBone,motion,0);
            for(String suffix:new String[]{"l","r"}){
              var fold=instance.getBone("move_fb_fold_"+suffix);
              assert Math.abs(fold.rotation.angle()-Math.PI/2)<.01;
              var tip=instance.getBone("move_fb_tip_"+suffix);
              assert instance.getGlobalTransform(tip.index()).equals(instance.getGlobalTransform(fold.index()),.001f);
              fold.rotation.identity();
            }
          }
          System.out.println("Original gear OK "+file);
        }
      int count=0;
      var parts=new java.util.ArrayList<Object>();
      for(var c:model.chunks()){
        count+=c.vertexCount();
        String key=c.isRootAttached()?"root":model.bones()[c.attachBoneIndex()].name();
        if (file.contains("su_24m") && key.startsWith("move_fb_") &&
            (key.startsWith("move_fb_mid_") || key.startsWith("move_fb_round_")))
            assert c.vertexCount()==0 : "Unexpected geometry on "+key;
        parts.add(java.util.List.of(key,c.vertices(),c.quads()));
      }
      assert count>1500;
      if(file.contains("su_24m")){
        for(int k=1;k<=2;k++)for(int j=1;j<=2;j++) assert instance.getBone(k==1?"move_fb_rack_1_"+j:"move_fb_store_"+j)!=null;
        for(int i=0;i<28;i++)assert instance.getBone("move_fb_round_"+i)!=null;
      }else if(!file.contains("projectile")){
        int slots=file.contains("mig_29")?1:2;
        for(int k=0;k<slots;k++)for(int j=1;j<=4/slots;j++)assert instance.getBone("move_fb_rack_"+k+"_"+j)!=null;
      }
      if(!file.contains("projectile")){
        int extra=file.contains("mig_29")?1:2;
        for(int i=1;i<=2;i++){
          assert instance.getBone("move_fb_rack_"+extra+"_"+i)!=null;
          assert instance.getBone("move_fb_extra_pylon_"+(i==1?"l":"r"))!=null;
        }
      }
      if(Boolean.getBoolean("export"))Files.writeString(Path.of(Path.of(file).getFileName()+".baked"),gson.toJson(parts));
      System.out.println("Baked "+file);
    }
  }
}
