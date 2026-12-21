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
        assert Weapon.layout(FlightBlocks.F22).length==3;
        for(int i=0;i<3;i++){
            assert Weapon.capacity(FlightBlocks.F22,i)==2;
            assert b.queue(i,pilot,target);
            for(int t=0;t<25&&!b.tick(i,pilot,target);t++)assert b.busy();
            assert !b.busy()&&b.active==i&&b.position==RaptorBay.TRAVEL;
        }
        for(int mask=0;mask<16;mask++){
            assert RaptorBay.legacyMask(0,mask,3)+4*RaptorBay.legacyMask(2,mask,3)==mask;
            assert RaptorBay.legacyMask(1,mask,2)==2;
        }
        for(int variant:new int[]{2,3,7}){
            assert FlightScale.pin(variant,24000,32000);
            assert !FlightScale.pin(variant,40000,1);
        }
        assert !FlightScale.pin(9,18001,0);
        for(var mode:new Weapon.Mode[]{Weapon.Mode.IR,Weapon.Mode.SARH}){
            var seek=new Acquisition();
            seek.begin(3);
            assert !seek.advance(mode,false)&&seek.lost>0;
            seek.begin(4);
            for(int t=1;t<seek.duration(mode);t++)assert !seek.advance(mode,true);
            assert seek.advance(mode,true);
        }
        for(int v:new int[]{8,9})assert FlightAlerts.radio(v,"radio_threat").equals("us_threat");
        assert Cannon.capacity(FlightBlocks.F22)==480;
    }
}
