package flightblocks;
public final class LookCheck {
    public static void main(String[] args) {
        LookMotion m = new LookMotion();
        long t=1000000000L;
        m.update(t,0,true,179,0);
        m.update(t+=16000000,0,true,-178,110);
        assert m.yaw==-3 && m.pitch==76;
        m.update(t+=16000000,0,true,-10,-20);
        assert m.yaw==-135 && m.pitch==-54;
        m.update(t+=16000000,1,true,0,0);
        assert m.yaw==0 && m.pitch==0;
        for(int i=1;i<=360;i++){
            double x=LookMotion.wrap(-i);
            m.update(t+=5000000,1,true,x,0);
            m.update(t,1,true,x,0);
            assert m.yaw==LookMotion.wrap(i);
        }
        m.update(t+=16000000,1,true,-90,20);
        m.update(t+=16000000,1,false,-70,18);
        assert m.yaw>0 && m.yaw<90;
        for(int i=0;i<80;i++)m.update(t+=16000000,1,false,0,0);
        assert m.yaw==0 && m.pitch==0;
        m.update(t+=16000000,2,true,90,90);
        assert m.yaw==0 && m.pitch==0;
        System.out.println("Camera tests OK");
    }
}
