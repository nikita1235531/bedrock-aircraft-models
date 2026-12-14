package flightblocks;

public final class PresentationCheck {
    public static void main(String[] args) {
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
