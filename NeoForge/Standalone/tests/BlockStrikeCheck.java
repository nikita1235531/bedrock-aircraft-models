package flightblocks;

import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

final class BlockStrikeCheck {
    private static BlockStrike.State state(int id,float gear,float fold,long damage){
        return new BlockStrike.State(id,gear,fold,0,damage,0,0,0,0,0,0);
    }
    private static List<BlockStrike.Hit> scan(BlockStrike.State s,Vec3 v,AABB b){
        return BlockStrike.sweep(s,new Quaterniond(),Vec3.ZERO,v,List.of(b),true);
    }
    static void run(){
        var tri=new TriangleSweep();
        var a=new Vector3d(0,0,0);
        var b=new Vector3d(0,1,0);
        var c=new Vector3d(1,0,0);
        var fast=new Vec3(0,0,-18);
        assert Math.abs(tri.entry(a,b,c,new AABB(.25,.25,-10,.3,.3,-9),fast)-.5)<1e-8;
        assert !Double.isFinite(tri.entry(a,b,c,new AABB(.75,.75,-10,1,1,-9),fast));
        float panel=0;
        for(int i=0;i<20;i++)panel=Airbrake.step(panel,1);
        assert panel==1;
        for(int i=0;i<20;i++)panel=Airbrake.step(panel,0);
        assert panel==0;
        for(int id=0;id<FlightBlocks.IDS.length;id++){
            var s=state(id,0,0,0);
            var wing=WingDamage.layout(id);
            var nose=scan(s,fast,new AABB(-.3,1.9,-16,.3,3.2,-15));
            assert !nose.isEmpty()&&nose.getFirst().zone()==-1:id+" nose "+nose;
            var runway=new AABB(-20,-1,-25,20,0,20);
            var roll=scan(state(id,1,0,0),new Vec3(0,-.01,-1),runway);
            assert roll.isEmpty():id+" taxi "+roll;
            var water=BlockStrike.sweep(state(id,1,0,0),new Quaterniond(),Vec3.ZERO,new Vec3(0,-.4,0),List.of(runway),0,0);
            assert !water.isEmpty()&&water.getFirst().zone()<0&&!water.getFirst().hull():id+" water landing";
            assert BlockStrike.sweep(s,new Quaterniond(),new Vec3(0,5,0),fast,List.of(runway),0,0).isEmpty();
            var drop=new Vec3(0,-4,0);
            var belly=scan(s,drop,runway);
            assert !belly.isEmpty()&&belly.getFirst().hull():id+" belly "+belly;
            assert Math.abs(belly.getFirst().point().y)<1e-5:id+" sparks inside runway";
            var gear=BlockStrike.sweep(state(id,1,0,0),new Quaterniond(),Vec3.ZERO,drop,List.of(runway),false);
            assert !gear.isEmpty()&&!gear.getFirst().hull():id+" gear mistaken for hull";
            for(int side=0;side<2;side++){
                double x=(side==0?-1:1)*(wing.span-.12);
                var post=new AABB(x-.06,wing.height-.55,-6,x+.06,wing.height+.55,-5.95);
                var hits=scan(s,fast,post);
                assert !hits.isEmpty()&&hits.getFirst().zone()==side*3+2&&!hits.getFirst().hull():id+" tip "+hits;
                var spray=BlockStrike.sweep(s,new Quaterniond(),Vec3.ZERO,fast,List.of(post),0,0);
                assert spray.getFirst().zone()<0&&!spray.getFirst().hull():id+" wing in water";
                var broken=state(id,0,0,WingDamage.impact(0,side*3+2,40));
                assert scan(broken,fast,post).isEmpty():id+" detached tip";
                double mid=(side==0?-1:1)*(wing.mid+wing.cut)*.5;
                var wall=new AABB(mid-.1,wing.height-.10,-5,mid+.1,wing.height+.10,-4);
                var contacts=scan(s,new Vec3(0,0,-8),wall);
                assert !contacts.isEmpty()&&contacts.getFirst().zone()>=0&&contacts.getFirst().zone()/3==side:id+" mid "+contacts;
                var missing=state(id,0,0,WingDamage.impact(0,side*3+1,40));
                assert scan(missing,new Vec3(0,0,-8),wall).isEmpty():id+" detached wing";
                if(id==5)assert scan(state(id,0,1,0),fast,post).isEmpty();
                if(id==2||id==3){
                    var swept=new BlockStrike.State(id,0,0,420,0,0,0,0,0,0,0);
                    assert scan(swept,fast,post).isEmpty();
                }
                var rotated=new Quaterniond().rotateZ(Math.PI/2);
                var high=new AABB(2.4-wing.height-.55,2.4+x-.06,-6,2.4-wing.height+.55,2.4+x+.06,-5.95);
                var banked=BlockStrike.sweep(s,rotated,Vec3.ZERO,fast,List.of(high),false);
                assert !banked.isEmpty()&&banked.getFirst().zone()==side*3+2:id+" roll "+banked;
            }
            // Sample both directions, including each leg's delayed start and closing phase.
            for(int leg=-1;leg<=1;leg++){
                float previous=1;
                boolean shortened=false,hidden=false;
                for(int tick=0;tick<=100;tick++){
                    float t=tick/100f;
                    var pose=LandingGear.pose(id,"move_gear_"+leg,t);
                    var door=LandingGear.pose(id,"move_fb_door_"+leg+"_0_1",t);
                    var strut=LandingGear.pose(id,"move_fb_strut_"+leg,t);
                    var bogie=LandingGear.pose(id,"move_fb_bogie_"+leg,t);
                    float size=strut==null?0:strut.scaleX();
                    assert size>=0&&size<=previous;
                    if(tick<=50)assert size==1;
                    // The whole leg of the Su-24 and Rafale fits its well, so the sleeve stays.
                    if(id==2||id==3||id==7){assert (strut==null)==(pose==null)&&(strut==null||size==1);continue;}
                    if(tick>=76)assert strut==null;
                    if(strut!=null)assert size>0&&strut.scaleYZ()==size;
                    if(size>0&&size<1)shortened=true;
                    if(size==0&&LandingGear.fold(LandingGear.phase(leg,t))<1)hidden=true;
                    previous=size;
                    if(pose!=null){
                        assert bogie!=null&&bogie.scaleX()==1&&bogie.scaleYZ()==1;
                        assert pose.scaleX()==1&&pose.scaleYZ()==1;
                        assert door!=null&&Float.isFinite(pose.rotation().w);
                        if(LandingGear.fold(LandingGear.phase(leg,t))<1)assert LandingGear.door(LandingGear.phase(leg,t))==1;
                    }
                    if(tick==100)assert pose==null&&bogie==null;
                }
                assert id==2||id==3||id==7||shortened&&hidden:id+" strut "+leg;
            }
        }
        System.out.println("10 airframes: continuous block contacts, both wing tips, detachments, runway and gear timing OK");
    }
}
