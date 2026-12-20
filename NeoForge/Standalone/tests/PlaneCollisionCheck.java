package flightblocks;

import flightblocks.PlaneCollision.OBB;
import net.minecraft.world.phys.AABB;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class PlaneCollisionCheck {
    public static void main(String[] args){
        for(int variant=0;variant<7;variant++){
            var model=PlaneCollision.parts(variant,new Vector3d(),new Quaterniond(),1,0,0,0);
            int n=variant<4?27:29;
            assert model.size()==n;
            var clean=PlaneCollision.parts(variant,new Vector3d(),new Quaterniond(),0,0,0,0);
            assert clean.size()==n-3;
            var broken=PlaneCollision.parts(variant,new Vector3d(),new Quaterniond(),1,0,0,WingDamage.hit(0,2,100));
            assert broken.size()==n-1;
            var tip=model.get(n-5).center();
            var moved=PlaneCollision.parts(variant,new Vector3d(),new Quaterniond(),1,1,420,0).get(n-5).center();
            if(variant==5)assert moved.y>tip.y && moved.x<tip.x;
            if(variant==2)assert moved.z>tip.z && moved.x<tip.x;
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
