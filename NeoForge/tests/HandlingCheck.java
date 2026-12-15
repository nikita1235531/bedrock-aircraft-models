package flightblocks;

public class HandlingCheck {
    public static void main(String[] args){
        FlightHandling h=new FlightHandling();
        h.update(1,-1,2,0,0);
        assert h.x>0 && h.x<1 && h.y==-h.x && h.turn==0 && h.retention==1;
        float normal=h.x;
        h.reset();
        h.update(1,0,.2f,60,0);
        assert h.x<normal && h.turn==0 && h.retention==1;
        h.reset();
        h.update(1,0,6,0,0);
        assert h.x<normal;
        h.update(0,0,2,55,0);
        float right=h.turn;
        assert right>0 && h.retention<1;
        h.update(0,0,2,-55,0);
        assert h.turn==-right;
        h.update(-1,0,2,55,0);
        assert h.turn==0 && h.x<0;
        h.update(0,0,2,55,85);
        assert h.turn==0;
        for(int i=0;i<20;i++)h.update(0,0,2,180,0);
        assert h.turn==0 && h.x==0 && h.retention==1;
        for(int bank=-180;bank<=180;bank++)for(int t=0;t<80;t++){
            h.update(0,0,t/10f,bank,0);
            assert Math.abs(h.turn)<=.48f && h.retention>=.996f && h.retention<=1;
        }
        h.reset();
        assert h.turn==0 && h.retention==1 && h.x==0 && h.y==0;
    }
}
