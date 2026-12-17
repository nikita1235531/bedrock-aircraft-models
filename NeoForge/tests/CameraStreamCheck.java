package flightblocks;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

public final class CameraStreamCheck {
    public static void main(String[] args) {
        var trip=new FlightLink.Trip(Vec3.ZERO);
        trip.sample(new Vec3(3,4,0));
        trip.sample(new Vec3(3,4,7));
        assert trip.distance==12;
        var stream=new ViewStream();
        assert !stream.active() && !stream.receive(27,0);
        stream.start(27,true,10);
        assert stream.bridgeGap(true,5) && !stream.bridgeGap(true,6) && !stream.bridgeGap(false,0);
        assert stream.matches(27) && !stream.lost(true,15);
        stream.start(91,true,16); // native AMW handoff
        assert !stream.receive(27,18);
        assert stream.receive(91,25);
        assert !stream.lost(true,85) && stream.lost(false,86);
        stream.clear();
        assert !stream.matches(91) && !stream.receive(91,90);
        stream.start(234,false,100);
        assert stream.lost(true,101) && !stream.lost(false,500);
        var buffer=new FriendlyByteBuf(Unpooled.buffer());
        try{
            for(int kind=1;kind<=3;kind++)for(int age:new int[]{0,128,10000,-1}){
                var frame=new FlightLink.ViewSample(91,new Vec3(300.625,-21.5,-5010.125),-179.25f,80.5f,age,kind,670f,1234.125);
                FlightLink.ViewSample.CODEC.encode(buffer,frame);
                assert frame.equals(FlightLink.ViewSample.CODEC.decode(buffer));
                assert !buffer.isReadable();
            }
        }finally{buffer.release();}
        System.out.println("Camera handoff, remote frames, timeout, stop and packet round-trip OK");
    }
}
