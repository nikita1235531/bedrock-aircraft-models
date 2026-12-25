package flightblocks;

import java.util.HashSet;

final class MotorStyleCheck {
    static void run(){
        var flashes=new HashSet<String>();
        var plumes=new HashSet<String>();
        var wakes=new HashSet<String>();
        for(var w:Weapon.values()){
            var s=MotorStyle.of(w);
            if(w==Weapon.KAB500){
                assert s==null&&MissileVisual.power(w,30)==0;
                continue;
            }
            assert s!=null&&s.name().equals(w.name());
            assert flashes.add(s.flash+":"+s.size+":"+s.duration);
            assert plumes.add(s.jet+":"+s.radius+":"+s.length);
            assert wakes.add(s.wake+":"+s.density+":"+s.life);
            int burn=MissileVisual.burn(w);
            assert s.smoke(0,burn)==0&&s.smoke(1,burn)>0&&s.smoke(burn+24,burn)==0;
            for(int t=0;t<=burn+24;t++){
                float density=s.smoke(t,burn);
                assert density>=0&&density<=1;
                if(w.foldingCruise()){
                    assert s.flame(t)==0;
                    if(t>16)assert density==0;
                }
            }
        }
        assert wakes.size()==MotorStyle.values().length;
    }
}
