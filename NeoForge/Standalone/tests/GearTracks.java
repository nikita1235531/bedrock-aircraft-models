package flightblocks;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;

/** Feed actual hinge and door transformations to tools/check_gear.py. */
public final class GearTracks {
    public static void main(String[] args) throws IOException {
        try(var out=new PrintWriter(Files.newBufferedWriter(Path.of(args[0])))){
            for(int id=0;id<FlightBlocks.IDS.length;id++){
                for(int tick=0;tick<=80;tick++){
                    for(int leg=-1;leg<=1;leg++){
                        write(out,id,tick,"move_gear_"+leg);
                        write(out,id,tick,"move_fb_strut_"+leg);
                        write(out,id,tick,"move_fb_bogie_"+leg);
                        for(int i=0;i<8;i++){
                            write(out,id,tick,"move_fb_door_"+leg+"_"+i+"_-1");
                            write(out,id,tick,"move_fb_door_"+leg+"_"+i+"_1");
                        }
                    }
                }
            }
        }
    }

    private static void write(PrintWriter out,int id,int tick,String name){
        var pose=LandingGear.pose(id,name,tick/80f);
        if(pose==null)return;
        var q=pose.rotation();
        out.println(id+" "+tick+" "+name+" "+pose.x()+" "+pose.y()+" "+pose.scaleX()+" "+pose.scaleYZ()+" "+
            q.x+" "+q.y+" "+q.z+" "+q.w);
    }
}
