package flightblocks;

import java.io.DataInputStream;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Meshes of the ground launchers: every joint the renderer turns exists, every tube has its cap, the track closes. */
final class StationMeshCheck {
    static void run() throws Exception{
        for(String id:new String[]{"pantsir_s1","tor_m2"}){
            var parent=new HashMap<String,String>();
            try(var in=new DataInputStream(new GZIPInputStream(StationMeshCheck.class.getResourceAsStream("/assets/flightblocks/aircraft/"+id+".mesh")))){
                for(int n=in.readInt();n>0;n--){
                    String name=in.readUTF();
                    parent.put(name,in.readUTF());
                    in.skipNBytes(16);
                    in.skipNBytes(36L*in.readInt());
                }
                assert in.read()==-1;
            }
            var spec=AirDefense.spec(id);
            for(int i=0;i<spec.tubes();i++)assert parent.containsKey("cap_"+i):id+" tube "+i;
            assert !parent.containsKey("cap_"+spec.tubes());
            for(String joint:id.equals("tor_m2")?List.of("turret","antenna","antenna_fold","door","cell_l","cell_r","link","wheel_8_r"):List.of("turret","guns_l","guns_r","gun_l0","gun_l1","gun_r0","gun_r1","cover_0","bore_11","crew_l","crew_r","whip_l","live_screen_op1","live_screen_op3","ops_console","antenna","antenna_fold","tracker","door","jack_1_r","wheel_3_l"))
                assert parent.containsKey(joint):id+" "+joint;
            boolean tor=id.equals("tor_m2");
            for(int i=0;i<(tor?6:8);i++){
                assert parent.containsKey("needle_"+i):id+" needle "+i;
                // The axis of a needle points at the driver, so it turns in the plane of the dial.
                var q=MotionTable.turn(id,"needle_"+i,1);
                assert q.z>.4&&Math.abs(q.x)<.01:id+" "+q;
            }
            for(int i=0;i<(tor?4:6);i++)assert parent.containsKey("lamp_"+i):id+" lamp "+i;
            for(String joint:tor?List.of("ctl_steer_l","ctl_steer_r","ctl_pedal_gas","live_screen_1","live_screen_2"):List.of("ctl_steering_wheel","ctl_pedal_brake","ctl_gear_lever","live_screen_1","live_screen_2"))
                assert parent.containsKey(joint):id+" "+joint;
            for(String p:parent.values())assert p.isEmpty()||parent.containsKey(p):id+" "+p;
        }
        // A heavy turret starts and stops softly, arrives, and never runs past its mark.
        for(float way:new float[]{1,12,90,180}){
            float at=0,rate=0,before=0,most=0;
            int ticks=0;
            while(Math.abs(way-at)>.01f&&ticks++<200){
                rate=AirDefense.drive(rate,way-at,7.5f);
                assert Math.abs(rate-before)<=1.8f:way+" jerks "+before+" to "+rate;
                before=rate;at+=rate;most=Math.max(most,Math.abs(rate));
                assert at<=way+.01f:way+" overshoots "+at;
            }
            assert ticks<way/7.5+16:way+" takes "+ticks;
            assert most<=7.5f&&(way<90||most>7):way+" top "+most;
        }
        var belt=MotionTable.belt("tor_m2");
        assert belt!=null&&MotionTable.belt("pantsir_s1")==null;
        for(int i=0;i<belt.links().length;i++){
            float[] a=belt.links()[i],b=belt.links()[(i+1)%belt.links().length];
            double step=Math.hypot(a[0]-b[0],a[1]-b[1]);
            assert Math.abs(step-belt.pitch())<.05:i+" "+step;
        }
    }
}
