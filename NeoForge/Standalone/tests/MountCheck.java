package flightblocks;

import net.minecraft.world.phys.Vec3;

/** Climbing in and out: hands and feet reach what they hold, nothing jumps, and the way ends in the seat. */
final class MountCheck {
    static void run(){
        int ways=0;
        double worst=0;
        String where="";
        for(int craft=0;craft<10;craft++)for(int seat=0;seat<4;seat++)for(int door=0;door<3;door++){
            boolean tor=craft==Mount.TOR,jet=Mount.jet(craft);
            boolean fits=jet?seat<(craft==3||craft==4||craft==6?2:1)&&door==Mount.door(craft,seat)
                :tor?seat<3&&door==(seat==0?0:2):seat==0?door==0:door==(seat==1?1:seat==3?2:door==0?-1:door);
            if(!fits)continue;
            ways++;
            for(boolean out:new boolean[]{false,true}){
                String id="craft "+craft+" seat "+seat+" door "+door+(out?" out":" in");
                var origin=new Vec3(100,64,-40);
                float yaw=37;
                var start=origin.add(Mount.exit(craft,seat,door).yRot((float)Math.toRadians(180-yaw)));
                var m=new Mount(1,origin,yaw,0,0,craft,seat,door,start,out);
                int total=m.total();
                assert total>60&&total<190:id+" takes "+total;
                Vec3 last=null;
                for(int i=0;i<=total;i++){
                    var p=m.pose(i);
                    var at=m.at(i);
                    if(last!=null)assert at.distanceTo(last)<.30:id+" jumps "+at.distanceTo(last)+" at "+i+" of "+total;
                    assert at.y>=origin.y:id+" sinks into the ground at "+i;
                    last=at;
                    if(m.walking(i))continue;
                    for(int n=0;n<4;n++){
                        if(!p.held()[n])continue;
                        boolean foot=n<2;
                        Vec3 root=foot?Mount.hipJoint(p.hip(),p.yaw(),p.scale(),n):Mount.shoulder(p.hip(),p.yaw(),p.lean(),p.scale(),n-2);
                        double over=root.distanceTo(p.limbs()[n])-(foot?Mount.LEG:Mount.ARM)*p.scale();
                        if(over>worst){worst=over;where=id+" limb "+n+" tick "+i+" of "+total+" hip "+p.hip()+" goal "+p.limbs()[n];}
                    }
                }
                Vec3 seated=m.at(out?0:total).add(0,Mount.EYE,0),eye=Mount.eye(craft,seat).yRot((float)Math.toRadians(180-yaw)).add(origin);
                assert seated.distanceTo(eye)<(jet?.06:.03):id+" ends "+seated.distanceTo(eye)+" from the seat";
                assert m.at(out?total:0).distanceTo(start)<.05:id+" starts "+m.at(out?total:0).distanceTo(start);
            }
        }
        assert ways==19:ways;
        assert worst<.24:worst+" short: "+where;
        System.out.printf(java.util.Locale.ROOT,"climbing: %d ways, a limb misses its hold by %.3f at most (%s)%n",ways,worst,where);
    }
}
