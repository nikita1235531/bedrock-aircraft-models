package flightblocks;

public final class FlightHudCheck {
    public static void main(String[] args) {
        for(int w=320;w<=1920;w++)assert w/2-FlightHud.radius(w)>100;
        for(int i=0;i<=100;i++){
            float a=FlightHud.bearing(179,-179,i/100f);
            assert Math.abs(a-(359+i*.02f))<.001;
            assert Math.abs(FlightHud.bearing(-179,179,i/100f)-(1-i*.02f))<.001;
        }
        int[][] pixels=new int[34][32];
        DamageState.Paint paint=(x,y,w,h,c)->{
            for(int i=x;i<x+w;i++)for(int j=y;j<y+h;j++)pixels[i][j]=c;
        };
        FlightHud.silhouette(paint,1,0,0,0);
        assert pixels[11][20]==0xff5fe0ac;
        FlightHud.silhouette(paint,.2f,1,AirframeHealth.hit(0,AirframeHealth.TAIL,80),60);
        assert pixels[11][20]==0xffff594c && pixels[20][20]==0xff5fe0ac;
        assert pixels[10][14]==0xffff594c && pixels[17][27]==0xffff6554;
        System.out.println("Compass, widths and damage colors OK");
    }
}
