package flightblocks;

public class AlertCheck {
    public static void main(String[] args){
        CabinAlert a=new CabinAlert();
        assert a.mode()==0;
        a.receive(false);
        assert a.mode()==1;
        a.receive(true);
        for(int i=0;i<60;i++){
            if(i%10==0)a.receive(true);
            a.tick();
            assert a.mode()==2;
        }
        a.receive(false);
        assert a.mode()==2;
        for(int i=0;i<14;i++)a.tick();
        assert a.mode()==1;
        for(int i=0;i<16;i++)a.tick();
        assert a.mode()==0;
        a.receive(true);
        a.clear();
        assert a.mode()==0;
        System.out.println("Cabin alerts OK");
    }
}
