package flightblocks;

final class BoardingCheck {
    static void run(){
        var profiles=new java.util.HashSet<Boarding.Profile>();
        for(int variant=0;variant<FlightBlocks.IDS.length;variant++){
            var profile=Boarding.profile(variant);
            profiles.add(profile);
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
