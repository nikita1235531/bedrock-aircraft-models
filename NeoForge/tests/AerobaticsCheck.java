package flightblocks;

public class AerobaticsCheck {
    public static void main(String[] args) {
        float[] roll=new float[3],pitch=new float[3],drag=new float[3];
        for(var type:Aerobatics.values()){
            var handling=new FlightHandling();
            for(int i=0;i<24;i++)handling.update(1,1,2,70,0,type);
            roll[type.ordinal()]=handling.x;
            pitch[type.ordinal()]=handling.y;
            drag[type.ordinal()]=1-handling.retention;
            for(boolean kulbit:new boolean[]{false,true}){
                assert !type.envelope(kulbit,0,0,0);
                assert !type.envelope(kulbit,2,34,0);
                assert !type.envelope(kulbit,2,0,45);
                assert type.envelope(kulbit,2,0,0);
                assert type.angle(kulbit,0)==0 && type.forward(kulbit,0)==1;
                float last=0,max=0,altitude=0;
                for(int tick=0;tick<=type.duration(kulbit);tick++){
                    float t=tick/(float)type.duration(kulbit);
                    float angle=type.angle(kulbit,t);
                    float speed=type.forward(kulbit,t);
                    assert speed>0 && speed<=1;
                    assert Math.abs(angle-last)<15;
                    if(kulbit)assert angle>=last;
                    last=angle;
                    max=Math.max(max,angle);
                    altitude+=type.lift(kulbit,t);
                    assert altitude>=-.0001;
                }
                assert Math.abs(altitude)<.0001;
                assert kulbit?last==360:last==0 && max>90 && max<130;
                assert type.forward(kulbit,1)<.8;
            }
        }
        assert roll[0]>roll[1] && roll[1]>roll[2];
        assert pitch[1]>pitch[0] && pitch[0]>pitch[2];
        assert drag[2]>drag[1] && drag[1]>drag[0];
        assert AircraftBlast.power(Float.NaN)==0 && AircraftBlast.power(-1)==0;
        assert AircraftBlast.power(16)==8 && AircraftBlast.power(20)==8;
        System.out.println("Handling profiles, Cobra, Kulbit and blast limits OK");
    }
}
