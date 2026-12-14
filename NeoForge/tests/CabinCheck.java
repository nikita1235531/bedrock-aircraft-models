package flightblocks;

import java.util.Arrays;
import java.util.HashSet;

public final class CabinCheck {
    public static void main(String[] args) {
        assert FlightScale.knots(0)==0;
        assert FlightScale.knots(185.2/72)==100;
        assert FlightScale.knots(5)==194;
        assert FlightScale.knots(4.5)==175;
        assert FlightScale.knots(4)==156;
        var variants=new HashSet<Integer>();
        for(var layout:PanelPixels.Layout.values()) for(boolean ru:new boolean[]{false,true})
            for(boolean night:new boolean[]{false,true}) for(boolean analog:new boolean[]{false,true}) {
                PanelPixels panel=new PanelPixels();
                panel.russian=ru;
                for(int speed:new int[]{0,300,1500,3000}) {
                    panel.draw(0,20,0,0,speed,1500,10,.5,.5,1,128,false);
                    panel.instruments(layout,speed,1500,.5,.5,analog,night);
                    assert variants.add(Arrays.hashCode(panel.pixels));
                }
            }
        System.out.println("Verified "+variants.size()+" display states");
    }
}
