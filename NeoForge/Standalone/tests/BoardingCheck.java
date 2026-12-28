package flightblocks;

import net.minecraft.world.phys.Vec3;

final class BoardingCheck {
    /** In and out along the same route without a jerk, and never faster than a walk. */
    private static void checkPath(Boarding.Profile profile,boolean bottom){
        Vec3 foot=new Vec3(bottom?0:profile.x()+.43,0,profile.z()+(bottom?.38:0));
        Vec3 top=new Vec3(profile.x(),profile.top(),profile.z());
        for(double distance:new double[]{0,.35,1.5,3.4}){
            Vec3 start=foot.add(distance,0,0),seat=top.add(-profile.x()-.34,-1.2,bottom?-1.71:.35),over=top.lerp(seat,.5).add(0,.17,0);
            var in=new Climb.Route(new Vec3[]{start,foot,top,over,seat},new int[]{Climb.pace(distance,.115),Boarding.climbTime(profile),
                Climb.pace(top.distanceTo(over),.05),Climb.pace(over.distanceTo(seat),.05)},0,1,0,false,false);
            for(var route:new Climb.Route[]{in,in.back(90)}){
                Vec3 prev=route.at(0),velocity=Vec3.ZERO;
                assert prev.distanceTo(route.leaving()?seat:start)<1e-8;
                for(int tick=1;tick<=route.total();tick++){
                    Vec3 point=route.at(tick),delta=point.subtract(prev);
                    assert delta.length()<.125:delta;
                    assert delta.distanceTo(velocity)<.022:"abrupt change at "+tick+" "+delta.distanceTo(velocity);
                    velocity=delta;prev=point;
                }
                assert prev.distanceTo(route.leaving()?start:seat)<1e-8&&velocity.length()<.01;
            }
            assert in.back(0).total()==in.total();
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
                assert Boarding.degrees(variant,"move_fb_canopy_right",progress)==profile.angle(progress);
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
