package flightblocks;

import java.util.UUID;

final class RaptorCheck {
    static void run(){
        var pilot=new UUID(1,1);
        var target=new UUID(2,2);
        var b=new RaptorBay();
        assert b.visible(6000,0)&&!b.visible(6000,1);
        assert !b.queue(0,pilot,null)&&!b.queue(0,null,target);
        for(int i=0;i<3;i++){
            assert b.queue(0,pilot,target);
            assert !b.tick(0,pilot,target);
            assert !b.tick(i==0?1:0,i==1?target:pilot,i==2?null:target);
            assert b.position==0&&!b.busy();
        }
        assert b.queue(0,pilot,target);
        assert !b.queue(0,pilot,target);
        for(int t=0;t<RaptorBay.TRAVEL;t++){
            assert !b.tick(0,pilot,target);
            b.animate(b.position);
            assert b.position==t+1&&b.opening>b.previous;
        }
        assert b.opening==1&&b.visible(0,12000)&&!b.visible(0,12001);
        assert b.tick(0,pilot,target);
        for(int t=0;t<20;t++){
            assert !b.tick(0,pilot,target);
            b.animate(b.position);
        }
        assert b.position==0&&b.opening==0&&!b.visible(7500,0);
        assert Weapon.capacity(FlightBlocks.F22,0)==4&&Weapon.capacity(FlightBlocks.F22,1)==2;
        assert Cannon.capacity(FlightBlocks.F22)==480;
    }
}
