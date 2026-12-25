package flightblocks;

import net.minecraft.world.phys.Vec3;

final class BoardingCheck {
    private static void checkPath(Boarding.Profile profile,boolean bottom){
        Vec3 foot=new Vec3(bottom?0:profile.x()+.43,0,profile.z()+(bottom?.38:0));
        Vec3 top=new Vec3(profile.x(),profile.top(),profile.z());
        for(double distance:new double[]{0,.35,1.5}){
            Vec3 start=foot.add(distance,0,0);
            Vec3 seat=top.add(-profile.x()-.34,-1.2,bottom?-1.71:.35);
            int approach=Boarding.duration(distance),climb=Boarding.duration(profile.top());
            int finish=Boarding.duration(top.distanceTo(seat)+.28);
            int end=approach+climb+finish;
            Vec3 prev=start,velocity=Vec3.ZERO;
            for(int tick=0;tick<=end;tick++){
                Vec3 point=Boarding.path(start,foot,top,seat,tick,approach,climb,finish);
                Vec3 delta=point.subtract(prev);
                assert delta.length()<.14:delta;
                assert delta.distanceTo(velocity)<.081:"abrupt change at "+tick;
                if(tick==approach)assert point.distanceTo(foot)<1e-8;
                if(tick>approach&&tick<=approach+climb)assert point.y>prev.y;
                if(tick==approach+climb)assert point.distanceTo(top)<1e-8;
                if(tick==end)assert point.distanceTo(seat)<1e-8&&delta.length()<.03;
                velocity=delta;
                prev=point;
            }
        }
    }
    static void run(){
        var profiles=new java.util.HashSet<Boarding.Profile>();
        for(int variant=0;variant<FlightBlocks.IDS.length;variant++){
            var profile=Boarding.profile(variant);
            profiles.add(profile);
            checkPath(profile,variant==6);
            float progress=0;
            for(int i=0;i<200;i++)progress=profile.step(progress,false);
            assert progress==0;
            for(int i=1;i<=profile.ticks();i++){
                float next=profile.step(progress,true);
                assert next>progress&&next<=1;
                assert (next==1)==(i==profile.ticks());
                assert Math.abs(profile.angle(next))>Math.abs(profile.angle(progress));
                progress=next;
            }
            assert profile.step(progress,true)==1;
            assert profile.angle(progress)==profile.degrees();
            if(variant==2||variant==3)
                assert Boarding.degrees(variant,"move_fb_canopy_right",progress)==-profile.angle(progress);
            for(int i=0;i<profile.ticks();i++)progress=profile.step(progress,false);
            assert progress==0;
        }
        assert profiles.size()==8;
        assert Boarding.profile(0).equals(Boarding.profile(1));
        assert Boarding.profile(2).equals(Boarding.profile(3));
        assert Boarding.profile(6).degrees()<0;
        System.out.println("10 closed spawn poses, hinge directions and full travel cycles OK");
    }
}
