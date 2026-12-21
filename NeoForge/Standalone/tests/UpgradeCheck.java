package flightblocks;

import static flightblocks.SystemFaults.*;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;

final class UpgradeCheck {
    static void run(){
        var f=new SystemFaults();
        assert f.pressure()==1&&f.elevator()==1&&f.leak()==0;
        assert f.strike(2,-1,-5,0,3,14)==-1&&f.state==0;
        assert f.strike(0,-1,-2,0,1,16)==HYDRAULICS;
        float pressure=f.pressure();
        assert pressure<1&&pressure>0;
        assert f.strike(-1,-1,0,0,-1,8)==TANK&&f.leak()>0;
        assert f.strike(-1,-1,0,1,-6,9)==GLASS;
        assert f.strike(-1,1,3,0,6,30)==LINKAGE&&f.jammed()&&f.elevator()==0;
        assert f.pressure()==pressure;
        int saved=f.state;
        f.repair(25);
        assert !f.jammed()&&f.elevator()>0&&f.leak()==0;
        f.repair(100);
        assert f.state==0;
        var scope=new WarningScope();
        for(int yaw=-360;yaw<=360;yaw+=45){
            for(int sector=0;sector<12;sector++){
                double angle=Math.toRadians(yaw+sector*30);
                scope.ping(-Math.sin(angle),Math.cos(angle),yaw,false);
                assert scope.mask==1<<sector;
                scope.ping(-Math.sin(angle),Math.cos(angle),yaw,true);
                assert scope.mask==4097<<sector;
                for(int i=0;i<10;i++)scope.tick();
                assert scope.mask==0;
            }
        }
        scope.ping(0,1,0,false);
        scope.tick();
        scope.ping(1,0,0,true);
        for(int i=0;i<9;i++)scope.tick();
        assert scope.mask==1<<21;
        scope.tick();
        assert scope.mask==0;
        var vapor=new Vapor();
        assert !vapor.cross(4,true)&&!vapor.cross(3,true)&&vapor.cross(3.55,true);
        assert !vapor.cross(3.45,true)&&!vapor.cross(3.6,true);
        for(int i=0;i<50;i++)assert !vapor.cross(3,false);
        assert !vapor.cross(3.6,true)&&!vapor.cross(3,true)&&vapor.cross(4,true);
        assert Vapor.vortex(2,2,true)&&!Vapor.vortex(2,2,false)&&Vapor.vortex(2,-3,false);
        var tape=new PoseTape();
        long damage=0x4513_2099_0033L;
        for(int i=0;i<52;i++)tape.append(i,-i,179,1,100-i,damage,i);
        int[] frames=tape.snapshot();
        int last=frames.length-PoseTape.STRIDE;
        assert frames.length==PoseTape.CAPACITY*PoseTape.STRIDE;
        assert frames[0]==3100&&frames[last]==5100&&frames[last+7]==51;
        assert PoseTape.wings(frames,last)==damage;
        var tag=new CompoundTag();
        tag.putIntArray("poses",frames);
        tag.putInt("faults",saved);
        tag.putString("part","tank");
        var packet=new FlightLink.Replay(tag);
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            FlightLink.Replay.CODEC.encode(buf,packet);
            assert buf.readableBytes()<1024;
            assert packet.equals(FlightLink.Replay.CODEC.decode(buf));
            assert !buf.isReadable();
        }finally{buf.release();}
        System.out.println("Faults, service, warning bearings, vapor, replay history and network round-trip OK");
    }
}
