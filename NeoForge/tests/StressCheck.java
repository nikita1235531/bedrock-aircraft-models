package flightblocks;

public final class StressCheck {
    public static void main(String[] args) {
        FlightStress state=new FlightStress();
        int flags=0;
        for(int i=0;i<2000;i++)flags=state.tick(1,true,1,1);
        assert flags==0;
        for(int i=0;i<750;i++)flags=state.tick(1,true,1,Throttle.MAX);
        assert (flags&255)>=70 && (flags>>8)==0;
        for(int i=0;i<250;i++)flags=state.tick(1,true,1,Throttle.MAX);
        assert (flags&65536)!=0 && (flags&131072)==0;
        for(int i=0;i<450;i++)flags=state.tick(1,true,1,1);
        assert (flags&65536)==0;
        for(int i=0;i<35;i++)flags=state.tick(1,true,10,1);
        assert (flags&131072)!=0;
        for(int i=0;i<75;i++)flags=state.tick(1,true,1,1);
        assert (flags>>8)==0;
        for(int i=0;i<15;i++)flags=state.tick(1,true,-8,1);
        assert (flags&0xff00)==0; // recovery grace period
        for(int i=0;i<60;i++)flags=state.tick(1,true,-8,1);
        assert (flags&131072)!=0;
        assert (state.tick(2,true,1,1)&0x2ff00)==0;
        for(int i=0;i<300;i++)flags=state.tick(-1,false,10,3);
        assert flags==0;
        System.out.println("Heat, cooling, blackout, recovery and pilot change OK");
    }
}
