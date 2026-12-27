package flightblocks;

import net.minecraft.world.phys.Vec3;

final class TrainingRouteCheck {
    static void run(){
        for(int variant=0;variant<10;variant++){
            double limit=FlightProfile.of(variant).limit();
            for(var route:TrainingRoute.values()){
                var start=route.offset(0,variant,0,0);
                assert start.length()>110;
                assert (start.z>0)==(route==TrainingRoute.TARGET);
                Vec3 pos=start,velocity=new Vec3(0,0,4);
                for(int tick=1;tick<=2400;tick++){
                    int ready=Math.floorMod(tick-21+140,240)-140;
                    if(tick<=20)ready=0;
                    var aim=route.offset(tick,variant,ready,0);
                    var desired=aim.subtract(pos).scale(.075).add(0,0,4);
                    velocity=velocity.lerp(desired,.22);
                    if(velocity.length()>limit)velocity=velocity.normalize().scale(limit);
                    pos=pos.add(velocity).add(0,0,-4);
                    assert pos.length()<200&&pos.y>0;
                    if(route==TrainingRoute.TARGET)assert pos.z>110;
                    else if(ready==-140)assert pos.length()<100&&pos.z<-55 : route+" "+pos;
                }
            }
        }
        var normal=TrainingRoute.TARGET.offset(50,0,0,0);
        var evade=TrainingRoute.TARGET.offset(50,0,0,1);
        assert evade.y>normal.y&&evade.x-normal.x>47;
        assert !normal.equals(TrainingRoute.TARGET.offset(50,6,0,0));
        System.out.println("30 training routes, attack cycles and evasive offset OK");
    }
}
