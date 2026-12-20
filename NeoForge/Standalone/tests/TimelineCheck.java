package flightblocks;
public final class TimelineCheck {
    public static void main(String[] args) {
        for(int fps:new int[]{1,3,6}){
            VisualTimeline t=new VisualTimeline();
            float prev=0;
            for(int i=0;i<160*fps;i++){
                double time=(double)i/fps;
                int packet=8*((int)time/8);
                if(time>=72 && time<74)packet-=16;
                float age=t.sample(time,packet);
                assert age>=prev && age-prev<=1.201f/fps;
                assert t.sample(time,packet)==age;
                prev=age;
            }
            assert prev>=120;
        }
        var stalled=new VisualTimeline();
        assert stalled.sample(0,0)==0;
        assert stalled.sample(99,0)<=1;
        assert new VisualTimeline().sample(22,140)==140;
        System.out.println("Timeline OK");
    }
}
