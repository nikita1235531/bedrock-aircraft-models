package flightblocks;

public final class LoadsCheck {
    public static void main(String[] args){
        var loads=new FlightLoads();
        for(int i=0;i<60;i++)loads.update(2,1,0,.06,0,0,.48);
        assert loads.g==1 && loads.drag==0 && loads.stall==0;
        for(int i=0;i<20;i++)loads.update(2,1,.3,.06,0,0,.48);
        assert loads.g>5 && loads.drag>.01 && loads.stall==0;
        for(int sign:new int[]{1,-1}){
            loads.reset();
            for(int i=0;i<60;i++)loads.update(.15,.55,0,.06,sign*60,0,.48);
            assert loads.stall>.9 && sign*loads.spin>.7;
            for(int i=0;i<60;i++)loads.update(2,1,0,.06,0,0,.48);
            assert loads.stall<.01 && Math.abs(loads.spin)<.01;
        }
    }
}
