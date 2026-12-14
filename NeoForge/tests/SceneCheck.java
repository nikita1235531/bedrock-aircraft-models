package flightblocks;
public final class SceneCheck {
    public static void main(String[] args) {
        long born=SceneTime.start("flightblocks/pending/456",800,700);
        assert born==456;
        assert SceneTime.start("flightblocks/test/456",800,700)==456;
        assert SceneTime.start(null,800,700)==700;
        assert SceneTime.start("flightblocks/x/bad",800,700)==700;
        assert !SceneTime.expired(1655,born);
        assert SceneTime.expired(1656,born);
        assert SceneTime.expired(8000,born);
        for(int fps:new int[]{30,60,144}){
            VisualTimeline t=new VisualTimeline();
            float prev=0;
            for(int i=0;i<fps*8;i++){
                double time=20.0*i/fps;
                float age=t.sample(42000+time,(float)time);
                float wing=StormMotion.swing(age);
                assert Math.abs(age-time)<.001;
                assert wing>=prev;
                if(time<=40)assert wing==0;
                if(time>=70)assert wing==StormMotion.swing(200);
                if(time<120)assert StormMotion.glow(age-120)==0;
                assert age==t.sample(42000+time,(float)time);
                prev=wing;
            }
        }
        System.out.println("Scene check OK");
    }
}
