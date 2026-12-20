package flightblocks;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.joml.Vector3f;
import com.google.gson.GsonBuilder;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.*;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.*;

public final class WingCheck {
    public static void main(String[] args)throws Exception{
        var gson=new GsonBuilder().registerTypeAdapter(CubesItem.class,new CubesItem.Deserializer()).create();
        for(WingDamage type:WingDamage.values()){
            String name=switch(type){case MIG->"mig_29";case FENCER->"su_24m";case FLANKER->"su_33";};
            String prefix="resources/assets/flightblocks/models/bedrock/vehicle/";
            var data=gson.fromJson(Files.readString(Path.of(prefix+name+".geo.json")),BedrockModelPOJO.class);
            var model=BakedBedrockModel.bake(data,BakerOptions.defaults().withPreservedBoneRegexes(Set.of("^move_.*","^dummy_.*")));
            var mesh=model.createInstance();
            var motion=new FlightMotion();
            for(int command:new int[]{-1,1}){
                mesh.resetPose();
                motion.aileron=command;
                AirframePose.apply(mesh::getBone,motion,0);
                for(String side:new String[]{"l","r"}){
                    var part=mesh.getBone("move_fb_ail_"+side);
                    var transform=mesh.getGlobalTransform(part.index());
                    var hinge=new Vector3f(part.definition().pivotX(),part.definition().pivotY(),part.definition().pivotZ());
                    var edge=new Vector3f(hinge).add(0,0,.1f).mulPosition(transform);
                    int up=side.equals("l")?-command:command;
                    assert (edge.y-hinge.y)*up>.02f : name+" "+side+" "+command;
                }
            }
            motion.aileron=1;

            for(int side=0;side<2;side++){
                int sign=side==0?1:-1;
                String suffix=side==0?"_l":"_r",other=side==0?"_r":"_l";
                String out=type==WingDamage.FLANKER?"move_fb_fold":"move_fb_break";
                for(int section=0;section<3;section++){
                    int zone=side*3+section;
                    double radius=switch(section){case 0->(type.root+type.mid)/2;case 1->(type.mid+type.cut)/2;default->(type.cut+type.span)/2;};
                    for(int step=0;step<=100;step++){
                        float travel=step/100f;
                        double x=radius,y=type.height,z=type==WingDamage.FENCER?3+section*.8:1+section*.9;
                        if(type==WingDamage.FENCER){
                            double angle=.49*travel;
                            x+=(Math.cos(angle)-.46*Math.sin(angle)-1)*(radius-type.root);
                            z+=(Math.sin(angle)+.46*(Math.cos(angle)-1))*(radius-type.root);
                        }else if(type==WingDamage.FLANKER && section==2){
                            x=type.cut+Math.cos(travel*Math.PI/2)*(radius-type.cut);
                            y+=Math.sin(travel*Math.PI/2)*(radius-type.cut);
                        }
                        assert type.zone(sign*x,y,-z,travel,travel)==zone:name+" "+zone+" "+step;
                    }
                    long state=0;
                    for(int amount:new int[]{0,15,35,49,1}){
                        state=WingDamage.hit(state,zone,amount);
                        mesh.resetPose();
                        int loss=WingDamage.lost(state,zone);
                        boolean gone=section==2 && loss==100;
                        var ail=mesh.getBone("move_fb_ail"+suffix);
                        var opposite=mesh.getBone("move_fb_ail"+other);
                        float rest=ail.z,otherRest=opposite.z;
                        AirframePose.apply(mesh::getBone,motion,0,state);
                        float shift=ail.z-rest,otherShift=opposite.z-otherRest;
                        assert otherShift>0;
                        assert mesh.getBone("move_fb_flex"+suffix).visible==!(section==0 && loss==100);
                        assert mesh.getBone("move_fb_flex"+other).visible;
                        if(gone || section==0 && loss==100 || section==1 && loss>=75){
                            assert Math.abs(shift)<1e-6 && Math.abs(ail.rotation.x)<1e-6 : name+" "+ail.z+" "+ail.rotation.x;
                        }else if(section==2 && loss>0){
                            assert shift>0 && shift<otherShift;
                        }else assert Math.abs(shift-otherShift)<1e-6;
                        assert mesh.getBone(out+suffix).visible==!gone;
                        assert mesh.getBone(out+other).visible;
                        assert mesh.getBone("move_fb_tip"+suffix).visible==!gone;
                        if(type!=WingDamage.FLANKER){
                            assert mesh.getBone("move_fb_ailbreak"+suffix).visible==!gone;
                            assert mesh.getBone("move_fb_breakcap"+suffix).visible==gone;
                        }
                        for(int i=0;i<6;i++)for(int stage=1;stage<=2;stage++){
                            String mark="move_fb_scar"+(i%3)+"_"+stage+(i<3?"_l":"_r");
                            boolean active=i==zone && !gone && stage==WingDamage.stage(loss);
                            assert mesh.getBone(mark).visible==active:name+" "+mark;
                        }
                        assert WingDamage.worst(state,1-side)==0;
                        assert WingDamage.control(state,1-side)==1;
                        assert WingDamage.pull(WingDamage.hit(state,(1-side)*3+section,loss))==0;
                    }
                    assert WingDamage.repair(state,100)==0;
                    WingPose.apply(mesh::getBone,0,motion);
                    assert mesh.getBone(out+suffix).visible;
                }
            }
            assert type.zone(.25,type.height,0,0,0)==-1;
            assert type.zone(3,type.height,-8,0,0)==-1;
            System.out.println(name+" both wings, damage stages, moving hit zones, fracture and repair OK");
        }
    }
}
