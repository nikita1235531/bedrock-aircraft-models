package flightblocks;

import com.atsuishio.superbwarfare.tools.OBB;
import net.minecraft.world.phys.AABB;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class PlaneCollisionCheck {
    public static void main(String[] args){
        var wing=new OBB(new Vector3d(4,2.5,-2),new Vector3d(2,.15,.6),
            new Quaterniond(),OBB.Part.BODY);
        var above=new AABB(3.7,7,-2.3,4.3,8.8,-1.7);
        assert Math.abs(PlaneCollision.limit(above,wing,1,-7)+4.35)<1e-6;
        assert PlaneCollision.limit(above.move(0,0,2),wing,1,-7)==-7;
        var side=new AABB(8,2,-2.3,8.6,3.8,-1.7);
        assert Math.abs(PlaneCollision.limit(side,wing,0,-8)+2)<1e-6;
        assert PlaneCollision.limit(side.move(-4,0,0),wing,0,4)==4;
        var rotated=new OBB(new Vector3d(4,2.5,-2),new Vector3d(2,.15,.6),
            new Quaterniond().rotateY(Math.PI/2),OBB.Part.BODY);
        assert Math.abs(PlaneCollision.limit(side,rotated,0,-8)+3.4)<1e-6;
    }
}
