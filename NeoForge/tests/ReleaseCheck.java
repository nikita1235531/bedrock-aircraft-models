package flightblocks;
import net.minecraft.world.phys.Vec3;
import flightblocks.compat.amw.movement.MountedReleaseFlight;
public class ReleaseCheck {
 public static void main(String[] args) {
    var a=new MountedReleaseFlight(new Vec3(0,0,1),Vec3.ZERO,12);
    var b=new ru.player.cruisemissiles.missile.MountedReleaseFlight(new Vec3(0,0,1),Vec3.ZERO,12);
    var va=a.initial;var vb=b.initial;
    assert va.equals(vb);
    int ticks=0;
    while(!a.finished() && ticks++<400){
        va=a.step(va,1);vb=b.step(vb,1);
        assert va.equals(vb) && a.finished()==b.finished() && a.engineActive()==b.engineActive();
        assert Double.isFinite(va.length());
        if(ticks==4)a=MountedReleaseFlight.load(a.save());
    }
    assert a.finished() && b.finished() && ticks>1;
    System.out.println("Release parity and save/restore OK, "+ticks+" ticks");
 }
}
