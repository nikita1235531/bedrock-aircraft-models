package flightblocks;

import net.minecraft.world.phys.Vec3;

final class FlareCourseCheck {
    static void run(){
        assert Tracer.nightFactor(0)==0;
        assert Math.abs(Tracer.nightFactor(.25f)-.5)<1e-6;
        assert Tracer.nightFactor(.5f)==1;
        assert Math.abs(Tracer.nightFactor(.75f)-.5)<1e-6;
        assert Tracer.nightFactor(1)==0;
        var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try{
            for(int flags=1;flags<=3;flags++){
                var shot=new Avionics.Trace(new Vec3(.25,100,-12),new Vec3(10,99,2),(flags&1)!=0,(flags&2)!=0);
                Avionics.Trace.CODEC.encode(buf,shot);
                assert shot.equals(Avionics.Trace.CODEC.decode(buf));
                assert !buf.isReadable();
            }
        }finally{buf.release();}
        for(Weapon w:Weapon.values())
            assert LaunchCourse.required(w)==(w==Weapon.STORM||w==Weapon.KH69);
        assert LaunchCourse.correction(0,100,0)==0;
        assert LaunchCourse.correction(-100,0,0)==90;
        assert LaunchCourse.correction(100,0,0)==-90;
        assert LaunchCourse.correction(0,-100,179)==1;
        assert LaunchCourse.correction(0,-100,-179)==-1;
        assert !LaunchCourse.aligned(LaunchCourse.correction(0,0,0));
        assert !LaunchCourse.aligned(LaunchCourse.correction(0,-10,0));
        for(int yaw=-720;yaw<=720;yaw+=5){
            for(double delta:new double[]{-179,-10.01,-10,0,10,10.01,179}){
                double rad=Math.toRadians(yaw+delta);
                double angle=LaunchCourse.correction(-Math.sin(rad),Math.cos(rad),yaw);
                assert Math.abs(angle-delta)<1.e-6;
                assert LaunchCourse.aligned(angle)==(Math.abs(delta)<=10);
            }
        }
        var ray=HudLayout.clip(0,0,800,400,60);
        assert ray.end().x()==60&&ray.end().y()==30;
        var across=HudLayout.clip(-500,8,500,8,40);
        assert across.start().x()==-40&&across.end().x()==40;
        assert HudLayout.clip(100,0,100,200,40)==null;
        assert HudLayout.clip(-200,200,200,200,40)==null;
        for(int delay=0;delay<FlarePath.PAIRS;delay++){
            Vec3 v=new Vec3(0,0,550./72);
            var left=new FlarePath(Vec3.ZERO,v,new Vec3(-.8,-.2,0),delay);
            var right=new FlarePath(Vec3.ZERO,v,new Vec3(.8,-.2,0),delay);
            assert left.at(delay).lengthSqr()==0;
            assert left.at(delay+1).z>6;
            for(int t=delay+1;t<=FlarePath.BURN;t++){
                var a=left.at(t);
                var b=right.at(t);
                assert a.x<0&&a.x==-b.x&&a.y==b.y&&a.z==b.z;
                assert a.y<left.at(t-1).y&&a.z<v.z*(t-delay);
            }
        }
    }
}
