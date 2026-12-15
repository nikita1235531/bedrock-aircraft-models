package flightblocks;
public final class AfterburnerCheck implements Afterburner.Vertex {
    int count;
    float length;
    public void emit(float x,float y,float z,int r,int g,int b,int a){
        assert x*x+y*y<.25f && z>=0 && z<4.2f;
        assert a>=0 && a<=255;
        count++;
        length=Math.max(length,z);
    }
    public static void main(String[] args){
        for(int detail=0;detail<=2;detail++){
            for(int t=0;t<100;t++){
                var full=new AfterburnerCheck();
                Afterburner.draw(0,t,detail,full);
                assert full.count==0;
                Afterburner.draw(1,t,detail,full);
                assert full.count==new int[]{3840,640,160}[detail];
                assert full.length>3.4f;
                var half=new AfterburnerCheck();
                Afterburner.draw(.5f,t,detail,half);
                assert half.length==full.length*.5f;
            }
        }
    }
}
