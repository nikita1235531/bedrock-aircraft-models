package flightblocks;

import java.util.HashSet;

/** Every missile has its own flash, flame and trail, and the phases of its real engine type. */
final class MotorStyleCheck {
    static void run(){
        var flashes=new HashSet<String>();
        var plumes=new HashSet<String>();
        var wakes=new HashSet<String>();
        for(var w:Weapon.values()){
            var s=MotorStyle.of(w);
            if(w==Weapon.KAB500){assert s==null;continue;}
            assert s!=null&&s.name().equals(w.name());
            var p=s.plume;
            var t=s.wake;
            assert flashes.add(s.flash.kind()+":"+s.flash.size()+":"+s.flash.duration()):w;
            assert plumes.add(p.jet+":"+p.radius+":"+p.length+":"+p.body):w;
            assert wakes.add(t.pattern+":"+t.rgb+":"+t.size+":"+t.amplitude+":"+t.pitch):w;
            int burn=MissileProfile.of(w).burn();
            assert s.trail(-1,burn)==0&&s.trail(1,burn)>0;
            assert t.linger>=60&&t.linger<=260&&t.opacity<=1;
            float peak=0;
            for(int i=0;i<=burn+60;i++){
                float flame=s.flame(i,burn),cruise=s.cruise(i,burn),trail=s.trail(i,burn);
                assert flame>=0&&flame<=1&&cruise>=0&&cruise<=1&&trail>=0&&trail<=1;
                peak=Math.max(peak,flame);
            }
            assert s.turbojet()?peak==0:peak>.95f:w;
            assert s.flame(burn+1,burn)==0;
            // Air-breathing engines keep a cruise jet, solid motors go dark.
            assert (s.cruise(burn+200,burn)>.99f)==(MissileProfile.of(w).jet()||w==Weapon.METEOR||w==Weapon.KH31):w;
            assert s.trail(burn+60,burn)==t.after:w;
        }
        assert wakes.size()==MotorStyle.values().length&&wakes.size()==26;
        // Published reduced-smoke motors stay fainter than the older Russian ones.
        for(var clean:new MotorStyle[]{MotorStyle.AIM9X,MotorStyle.AIM120C,MotorStyle.AIM120D,MotorStyle.MICA})
            for(var heavy:new MotorStyle[]{MotorStyle.R27,MotorStyle.R27ER,MotorStyle.R73,MotorStyle.KH29})
                assert clean.wake.opacity*2<heavy.wake.opacity&&clean.wake.linger<heavy.wake.linger;
        System.out.println("26 flames and 26 trails OK");
    }
}
