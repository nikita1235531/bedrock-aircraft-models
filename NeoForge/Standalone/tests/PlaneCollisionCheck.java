package flightblocks;

import flightblocks.PlaneCollision.OBB;
import net.minecraft.world.phys.AABB;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class PlaneCollisionCheck {
    private static double floor(java.util.List<OBB> parts){
        return parts.stream().mapToDouble(p->p.center().y-p.extents().y).min().getAsDouble();
    }
    private static double span(java.util.List<OBB> parts){
        return parts.stream().mapToDouble(p->p.center().x+p.extents().x).max().getAsDouble();
    }
    public static void main(String[] args){
        for(int variant=0;variant<FlightBlocks.IDS.length;variant++){
            var model=PlaneCollision.parts(variant,new Vector3d(),new Quaterniond(),1,0,0,0);
            double span=span(model);
            double[] expected={5.64,5.64,8.82,8.82,7.32,7.32,7.32,5.42,4.92,6.80};
            double[] nose={9.77,9.77,13.38,13.38,10.90,10.90,11.20,8.1,7.95,9.83};
            assert Math.abs(span-expected[variant])<.03:variant;
            assert Math.abs(model.stream().mapToDouble(p->p.center().z-p.extents().z).min().getAsDouble()+nose[variant])<.03;
            var clean=PlaneCollision.parts(variant,new Vector3d(),new Quaterniond(),0,0,0,0);
            assert floor(model)<.02 && floor(clean)>.4:variant+" "+floor(model)+" "+floor(clean);
            var broken=PlaneCollision.parts(variant,new Vector3d(),new Quaterniond(),1,0,0,WingDamage.hit(0,2,100));
            // One end panel is gone, whatever its open wing box adds.
            double left=broken.stream().mapToDouble(p->p.extents().x-p.center().x).max().getAsDouble();
            assert Math.min(left,span(broken))<span-.45:variant;
            for(int side=0;side<2;side++){
                int sign=side==0?-1:1;
                var tip=model.stream().max(java.util.Comparator.comparingDouble(p->sign*p.center().x+p.extents().x)).get();
                var site=tip.center();
                var start=new net.minecraft.world.phys.Vec3(site.x,site.y,site.z-1);
                var end=new net.minecraft.world.phys.Vec3(site.x,site.y,site.z+1);
                assert Double.isFinite(tip.entry(start,end));
                var high=start.add(0,0,1).add(0,20,0);
                var low=start.add(0,0,1).add(0,-20,0);
                assert AirRound.firstContact(model,high,low)<=1;
                assert !Double.isFinite(AirRound.firstContact(model,high,high.add(0,0,40)));
                var cut=PlaneCollision.parts(variant,new Vector3d(),new Quaterniond(),1,0,0,WingDamage.impact(0,3*side+1,36));
                assert cut.size()<model.size():variant;
                assert cut.stream().noneMatch(part->Double.isFinite(part.entry(start,end))):variant;
            }
            var moved=PlaneCollision.parts(variant,new Vector3d(),new Quaterniond(),1,1,420,0);
            if(variant==5||variant==2||variant==3)assert span(moved)<span-.9;
            var tail=BlockStrike.boxes(new BlockStrike.State(variant,1,0,0,0,15,0,0,0,0,0),new Vector3d(),new Quaterniond());
            assert tail.size()<model.size():variant;
        }
        var wing=new OBB(new Vector3d(4,2.5,-2),new Vector3d(2,.15,.6),
            new Quaterniond());
        var above=new AABB(3.7,7,-2.3,4.3,8.8,-1.7);
        assert Math.abs(PlaneCollision.limit(above,wing,1,-7)+4.35)<1e-6;
        assert PlaneCollision.limit(above.move(0,0,2),wing,1,-7)==-7;
        var side=new AABB(8,2,-2.3,8.6,3.8,-1.7);
        assert Math.abs(PlaneCollision.limit(side,wing,0,-8)+2)<1e-6;
        assert PlaneCollision.limit(side.move(-4,0,0),wing,0,4)==4;
        var rotated=new OBB(new Vector3d(4,2.5,-2),new Vector3d(2,.15,.6),
            new Quaterniond().rotateY(Math.PI/2));
        assert Math.abs(PlaneCollision.limit(side,rotated,0,-8)+3.4)<1e-6;
    }
}
