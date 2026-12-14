package flightblocks;
import net.minecraft.world.phys.Vec3;
public class DisplayCheck {
 public static void main(String[] args){
    assert MapPixels.world(72,144,-5.5,128)==-6;
    assert MapPixels.world(0,144,0,128)==-128;
    assert MapPixels.world(108,144,10,64)==42;
    for(int fps:new int[]{30,60,144}){
      var filter=new FrameFilter();
      double rawDiff=0,displayDiff=0;
      for(int f=0;f<fps*3;f++){
        Vec3 noisy=new Vec3(f*3.0/fps,(f%2==0?1:-1)*.25,1);
        Vec3 shown=filter.sample(noisy,1d/fps);
        if(f>fps){rawDiff+=Math.abs(noisy.y);displayDiff+=Math.abs(shown.y);}
        assert shown.distanceTo(noisy)<1;
      }
      assert displayDiff<rawDiff*.35;
      assert filter.sample(new Vec3(1000,0,0),.02).x==1000;
      System.out.println("Frame test "+fps+" fps OK");
    }
 }
}
