package flightblocks;

public final class EffectsCheck {
    public static void main(String[] args) {
        for(int steps:new int[]{1,3,8}) {
            FlightMotion m=new FlightMotion();
            for(int i=0;i<=steps;i++)m.animate((double)i/steps,true,false,.8f,0,0,.5);
            assert Math.abs(m.wheel-8)<.00001;
            for(boolean su24:new boolean[]{false,true}) {
                assert m.wheelAngle(true,su24)<m.wheelAngle(false,su24);
                assert m.wheelAngle(false,su24)<0;
            }
            m.animate(2,true,false,.5f,0,0,-.5);
            assert Math.abs(m.wheel)<.00001;
            m.animate(3,true,false,1,0,0,0);
            assert Math.abs(m.wheel)<.00001;
            m.animate(4,true,false,1,0,0,1);
            m.animate(5,false,false,1,0,0,1);
            assert m.wheel>16 && m.wheel<32;
            for(int i=6;i<60;i++)m.animate(i,false,false,1,0,0,1);
            double distance=m.wheel;
            m.animate(60,false,false,1,0,0,1);
            assert m.wheel==distance;
            m.animate(100,true,false,1,0,0,1);
            assert m.wheel==distance;
            m.update(0,false,false,0,1,1);
            assert m.flame==0;
            m.update(7,false,false,0,1,1.6f);
            assert m.flame==1;
            m.update(8,false,true,0,1,1.6f);
            assert m.flame==0;
        }
        assert AircraftLights.radiance(0,1,0)==0;
        float idle=AircraftLights.radiance(.34f,0,0);
        float cruise=AircraftLights.radiance(.34f,1,0);
        assert idle>0 && idle<cruise && cruise<1;
        assert AircraftLights.radiance(.34f,1.4f,1)==1;
        assert AircraftLights.radiance(.82f,1,0)==1;
        assert AircraftLights.falloff(0,0)==1;
        assert AircraftLights.falloff(6,0)==0 && AircraftLights.falloff(0,3)==0;
        assert AircraftLights.falloff(0,-2)==AircraftLights.falloff(0,2);
        assert AircraftLights.falloff(0,2)<AircraftLights.falloff(2,0);
        System.out.println("Wheel travel, coast, thrust and lamp falloff OK");
    }
}
