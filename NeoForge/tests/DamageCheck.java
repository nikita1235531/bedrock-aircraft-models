package flightblocks;

public final class DamageCheck {
    public static void main(String[] args){
        for(int i=-100;i<=200;i++){
            float uv=DebrisUV.coordinate(i/100f);
            assert uv>=6.5f/16 && uv<=8.5f/16;
        }
        DamageState s=new DamageState();
        assert s.update(0,15,true)==0;
        assert s.update(1,0,false)==0;
        assert s.update(.9f,0,false)>0;
        assert s.update(.8f,0,false)==0;
        assert s.update(.8f,1,false)>0;
        assert s.update(.8f,1,false)==0;
        assert s.update(0,3,false)==DamageState.BREAKUP;
        assert s.update(0,15,true)==0;
        assert s.update(1,0,false)==0;
        assert s.update(.3f,0,true)==DamageState.BREAKUP;
        assert s.update(.3f,0,true)==0;
        for(int mask=0;mask<16;mask++){
            int[][] pixels=new int[34][32];
            DamageState.diagram((x,y,w,h,c)->{
                for(int i=x;i<x+w;i++)for(int j=y;j<y+h;j++)pixels[i][j]=c;
            },.45f,mask);
            assert pixels[16][1]==0xffffb44d;
            for(int i=0;i<4;i++){
                int color=i<2?pixels[11+9*i][20]:pixels[7+18*(i-2)][17];
                assert color==((mask&(1<<i))==0?0xff5fe0ac:0xffff594c);
            }
        }
        System.out.println("Damage OK");
    }
}
