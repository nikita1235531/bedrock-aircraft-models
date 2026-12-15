package flightblocks;
public final class AfterburnerCheck implements Afterburner.Vertex {
    int count,brightness,tip;
    float length;
    public void emit(float x,float y,float z,int r,int g,int b,int a){
        assert x*x+y*y<.32f && z>=0 && z<4.2f;
        assert a>=0 && a<=255;
        assert r>=0 && r<=255 && g>=0 && g<=255 && b>=0 && b<=255;
        if(z==0)assert x*x+y*y<=.113f;
        brightness+=a;
        if(z>length)tip=a;
        count++;
        length=Math.max(length,z);
    }
    public static void main(String[] args){
        for(int detail=0;detail<=2;detail++){
            for(int t=0;t<100;t++){
                var full=new AfterburnerCheck();
                Afterburner.draw(0,t,detail,.8f,.6f,full);
                assert full.count==0;
                Afterburner.draw(1,t,detail,.8f,.6f,full);
                assert full.count==new int[]{6144,1024,256}[detail];
                assert full.length>3.4f && full.tip==0;
                var rear=new AfterburnerCheck();
                Afterburner.draw(1,t,detail,0,0,rear);
                assert rear.brightness>0 && rear.brightness<full.brightness;
                var stopped=new AfterburnerCheck();
                Afterburner.draw(0,t,detail,0,0,stopped);
                assert stopped.count==0;
                var half=new AfterburnerCheck();
                Afterburner.draw(.5f,t,detail,.8f,.6f,half);
                assert half.length==full.length*.5f;
            }
        }
    }
}
