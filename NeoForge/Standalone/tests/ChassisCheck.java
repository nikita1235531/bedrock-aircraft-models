package flightblocks;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ChassisCheck {
    static void run(){
        assert Chassis.wheels.size()==8;
        assert Chassis.boxes("pantsir_s1",Vec3.ZERO,30,40,12,20,15).size()==24;
        assert Chassis.boxes("tor_m2",Vec3.ZERO,30,40,16,20,0).size()==5;
        // The boxes have to cover the drawn hull, front and rear.
        for(String id:new String[]{"pantsir_s1","tor_m2"}){
            double front=0,rear=0,top=0;
            for(var b:Chassis.boxes(id,Vec3.ZERO,0,0,0,0,0)){
                front=Math.max(front,b.center().z+b.extents().z);rear=Math.min(rear,b.center().z-b.extents().z);
                top=Math.max(top,b.center().y+b.extents().y);
            }
            assert front>4.6&&front<5&&rear< -4.4&&rear> -5&&top>3.4&&top<4.6:id+" "+front+" "+rear+" "+top;
        }
        for(var entry:Chassis.wheels.entrySet()){
            var id=entry.getKey();
            var wheels=entry.getValue();
            assert wheels.size()==(id.startsWith("iskander")?8:id.equals("d30")?2:id.equals("helicopter")?4:14);
            var boxes=Chassis.boxes(id,Vec3.ZERO,0,0,4,0,0);
            var rotated=Chassis.boxes(id,Vec3.ZERO,90,0,4,0,0);
            assert boxes.size()==rotated.size();
            for(int i=0;i<boxes.size();i++){
                var a=boxes.get(i);var b=rotated.get(i);
                assert Math.abs(a.center().z+b.center().x)<1e-6;
                assert Math.abs(a.center().x-b.center().z)<1e-6;
            }
            for(var wheel:wheels){
                double radius=wheel.r()*Chassis.scale(id)/16;
                assert Math.abs(Chassis.angle(wheel,radius,0,Chassis.scale(id))-1)<1e-5;
                assert Math.abs(Chassis.angle(wheel,-radius,0,Chassis.scale(id))+1)<1e-5;
                assert Chassis.angle(wheel,0,0,Chassis.scale(id))==0;
            }
            if(id.startsWith("iskander")){
                var box=new AABB(-.3,0,5,.3,1.8,5.6);
                double dz=-5;
                for(var b:boxes)dz=PlaneCollision.limit(box,b,2,dz);
                assert dz> -1.5&&dz< -1:id+" front "+dz;
                double free=-2;
                for(var b:rotated)free=PlaneCollision.limit(box,b,2,free);
                assert free==-2;
            }
            System.out.println(id+" rolling parts "+wheels.size()+" collision parts "+boxes.size());
        }
    }
}