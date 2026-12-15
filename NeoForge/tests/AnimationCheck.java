package flightblocks;

public final class AnimationCheck {
    public static void main(String[] args){
        var m=new FlightMotion();
        var lights=new EngineLights(false);
        var panel=new PanelPixels();
        panel.advance(-1,0,0);
        float peak=0;
        int previous=0;
        var frames=new java.util.HashSet<Integer>();
        for(int i=0;i<=100;i++){
            m.gear=i/100f;
            if(m.legTravel()>0 && m.legTravel()<1)assert m.doorOpen()>.999f;
            if(i==0 || i==100)assert m.doorOpen()==0;
            if(i==50)assert m.doorOpen()==1;
            lights.tick(true,true);
            peak=Math.max(peak,Math.abs(lights.vibration(.5f)));
            panel.advance(1,210,1.3);
            panel.instruments(PanelPixels.Layout.MIG,210,50,1.3,1,true,false);
            frames.add(java.util.Arrays.hashCode(panel.pixels));
        }
        assert peak>.07 && peak<.1 && lights.vibration(1)==0;
        assert frames.size()>5;
        for(int i=25;i<=100;i+=25){
            int c=PanelPixels.dim(0xffffff,i);
            assert c>previous;
            previous=c;
        }
        assert previous==0xffffff;
        m.gear=0;
        m.animate(0,true,false,.3f,3,0);
        assert m.steer>.4 && m.flex==0;
        m.animate(10,false,false,1,3,-3);
        assert m.steer==0 && m.flex>0;
        m.update(0,false,false,0,0,0);
        m.update(1,false,false,0,1,1.5f);
        assert m.throttle>0 && m.throttle<1.5 && m.aperture()>1 && m.aperture()<1.09;
        System.out.println("Cockpit and airframe animation OK");
    }
}
