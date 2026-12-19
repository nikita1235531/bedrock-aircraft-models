package flightblocks;

public final class PresentationCheck {
    public static void main(String[] args) {
        var control=new Throttle();
        for(int i=0;i<5;i++)assert control.update(1,true,false,false,1)==1;
        assert control.update(1,true,false,false,1)>1;
        float boosted=Throttle.MAX;
        for(int i=0;i<8;i++)boosted=control.update(boosted,false,false,false,1);
        assert boosted==1;
        assert control.update(1,true,false,true,1)>1;
        assert control.update(3,true,false,false,2)==1;
        control.reset();
        assert control.update(1,true,false,false,2)==1;
        assert control.update(1,false,true,false,2)<1;
        float power=0;
        for(int i=0;i<50;i++)power=Throttle.step(power,true,false,false);
        assert power==1 && Throttle.step(power,true,false,false)==1;
        assert Throttle.step(.56f,false,false,false)==.56f;
        assert Throttle.step(.56f,true,true,false)==.56f;
        for(int i=0;i<60;i++)power=Throttle.step(power,true,false,true);
        assert Throttle.percent(power)==110 && power==Throttle.MAX;
        assert Throttle.burner(power)==1 && Throttle.burner(1)==0;
        assert Throttle.limit(3)==Throttle.MAX && Throttle.limit(-1)==0;
        for(int i=0;i<500;i++){
            power=control.update(power,true,false,i%2==0,2);
            assert power<=Throttle.MAX;
        }
        assert power==Throttle.MAX;
        assert Throttle.step(1.02f,false,true,false)==1;
        for(int i=0;i<110;i++)power=Throttle.step(power,false,true,false);
        assert power==0 && Throttle.percent(power)==0;
        assert HazeWave.jetStrength(0,0,0)==0;
        assert HazeWave.jetStrength(0,0,1)<HazeWave.jetStrength(.5f,0,1);
        assert HazeWave.jetStrength(1,0,1)<HazeWave.jetStrength(1.42f,1,1);
        assert HazeWave.jetStrength(3,1,1)==1;
        assert FlightScale.hudRange(1999.0 * 1999.0);
        assert FlightScale.hudRange(2000.0 * 2000.0);
        assert FlightScale.hudRange(1200.0 * 1200.0 + 1600.0 * 1600.0);
        assert !FlightScale.hudRange(2000.01 * 2000.01);
        assert !FlightScale.hudRange(1200.0 * 1200.0 + 1600.0 * 1600.0 + 1);
        assert Presentation.detail(0,64*64,false)==0;
        assert Presentation.detail(0,65*65,false)==1;
        assert Presentation.detail(1,55*55,false)==1;
        assert Presentation.detail(1,54*54,false)==0;
        assert Presentation.detail(1,169*169,false)==2;
        assert Presentation.detail(2,149*149,false)==2;
        assert Presentation.detail(2,148*148,false)==1;
        assert Presentation.detail(2,999999,true)==0;
        var boxes=new Presentation.Boxes();
        boxes.add(68,4,184,17);
        for(int i=0;i<9;i++){
            int y=boxes.place(80,4,62,11,180);
            assert y>=22 && y+11<180;
            assert i==0 || y>=30+i*13-13;
        }
        assert boxes.place(3,4,54,11,180)==4;
        boxes.clear();
        assert boxes.place(80,4,62,11,180)==4;
        assert boxes.place(80,4,62,11,13)==-1;
        for(int fps:new int[]{30,60,144}){
            var t=new Presentation.Track();
            t.sample(0,0,1);
            for(int i=1;i<=fps;i++)t.sample(100,-10,1+i*1000000000L/fps);
            assert Math.abs(t.x-100*(1-Math.exp(-14)))<1e-8;
            t.sample(500,500,1000000002L);
            assert t.x==500 && t.z==500;
        }
        for(int kind=-3;kind<=3;kind++){
            assert Presentation.show(0,kind);
            assert Presentation.show(1,kind)==(kind==0);
            assert Presentation.show(2,kind)==(kind<0);
            assert Presentation.show(3,kind)==(kind>0);
        }
        int last=-10,sent=0;
        for(int tick=0;tick<200;tick+=5){
            if(Presentation.send(true,tick-last)){last=tick;sent++;}
            assert Presentation.send(false,tick-last);
        }
        assert sent==20;
        assert MapPanel.edgeScale(0,0,128)==1;
        assert MapPanel.edgeScale(-128,128,128)==1;
        assert MapPanel.edgeScale(-512,256,128)==.25;
        assert MapPanel.edgeScale(256,-512,128)==.25;
        for(int x=-900;x<=900;x+=13)for(int z=-900;z<=900;z+=17){
            double s=MapPanel.edgeScale(x,z,128);
            assert Math.max(Math.abs(x*s),Math.abs(z*s))<=128.00001;
            assert s==1 || Math.abs(Math.max(Math.abs(x*s),Math.abs(z*s))-128)<.00001;
        }
        for (int w=108; w<=162; w++) for (int side=48; side<=720; side++) {
            for (boolean card:new boolean[]{false,true}) {
                MapPanel p=MapPanel.layout(side,w,card);
                assert p.start()+p.rows()*MapPanel.ROW<=side;
                assert p.row(p.start()-.01)==-1 && p.row(side)==-1;
                if (p.card()>0) assert card && p.rows()>=2;
                for (int r=0;r<p.rows();r++) {
                    int y=p.start()+r*MapPanel.ROW;
                    assert p.row(y)==r && p.row(y+25.99)==r;
                }
            }
        }
        for (int i=0;i<16;i++) assert MapPanel.sprite(40+2*i)==i;
        assert MapPanel.sprite(0)==0 && MapPanel.sprite(120)==15;
        for (int i=0;i<=100;i++) for (int j=-50;j<=50;j++) {
            float u=i/100f,v=j/50f,s=HazeWave.envelope(u,v);
            assert s>=0 && s<=1 && Math.abs(HazeWave.wave(u,v,i))<=1;
            float fade=HazeWave.fade(u,v);
            assert fade>=0 && fade<=1 && (s!=0 || fade==0);
            for(int seed : new int[]{0,73}) {
                float r=HazeWave.ripple(u,v,i,seed);
                assert Math.abs(r)<=1;
                assert Math.abs(r-HazeWave.ripple(u,v,i+.001f,seed))<.004f;
            }
            if (i==0 || i==100 || Math.abs(j)==50) assert s==0;
        }
        for(int i=0;i<=1400;i++){
            double t=i*.01;
            assert Math.abs(CinePath.azimuth(t)-CinePath.azimuth(t+14))<1e-10;
            assert Math.abs(CinePath.elevation(t)-CinePath.elevation(t+14))<1e-10;
            assert Math.abs(CinePath.radius(t)-CinePath.radius(t+14))<1e-10;
            assert Math.abs(CinePath.azimuth(t)-CinePath.azimuth(t+.01))<.005;
        }
        for (int fps:new int[]{24,30,60,144})
            assert Math.abs(Math.pow(1-CinePath.damping(1./fps),fps)-Math.exp(-5.5))<1e-9;
        System.out.println("Map panel, sprite timing, heat haze and cinematic loop OK");
    }
}
