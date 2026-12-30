package flightblocks;

import java.util.*;

public final class SystemsTest {
    public static void main(String[] args) throws Exception {
        assert FlightScale.mapRadius(Weapon.SCALP)==40000;
        for(int distance:new int[]{513,6000,18001,40000}){
            assert FlightScale.pin(FlightBlocks.RAFALE,distance,0);
            assert FlightScale.radarScale(512,distance,0)>=distance;
        }
        assert !FlightScale.pin(FlightBlocks.RAFALE,40001,0);
        FleetArcCheck.run();
        ChassisCheck.run();
        StationMeshCheck.run();
        DashboardCheck.run();
        GroundDriveCheck.run();
        PlaneCollisionCheck.main(args);
        TrainingRouteCheck.run();
        BoardingCheck.run();
        WeaponCheck.run();
        PylonCheck.run();
        LivingCheck.run();
        TrolleyCheck.run();
        MissileMotionCheck.run();
        MotorStyleCheck.run();
        WreckCheck.run();
        TakeoffCheck.run();
        DamageZoneCheck.run();
        BlazeCheck.run();
        RicochetCheck.run();
        MountCheck.run();
        CockpitSeatTest.main(args);
        assert Airbrake.spoiler(0,1,1)==0;
        assert Airbrake.spoiler(12,1,0)==0;
        assert Airbrake.spoiler(28,1,0)==.5f;
        assert Airbrake.spoiler(60,1,0)==1;
        for(String side:new String[]{"l","r"}){
            for(int i=0;i<2;i++)assert WingDamage.visible("move_fb_spoiler_"+i+"_"+side,0,false);
            assert WingDamage.visible("move_fb_flap_"+side,0,false);
            assert WingDamage.visible("move_fb_slat_0_"+side,0,false);
        }
        FlareCourseCheck.run();
        AirRoundTest.main(args);
        BlockStrikeCheck.run();
        TailStrikeCheck.run();
        assert Dynamics.groundCrash(false,true,-.66,1,0,0);
        assert Dynamics.groundCrash(false,true,-.1,0,0,0);
        assert Dynamics.groundCrash(false,true,-.1,1,40,0);
        assert Dynamics.groundCrash(false,true,-.1,1,0,-80);
        assert !Dynamics.groundCrash(false,true,-.15,1,-5,2);
        assert !Dynamics.groundCrash(true,true,-.01,0,0,0);
        assert !Dynamics.groundCrash(false,false,-2,0,0,0);
        assert !Dynamics.groundCrash(false,true,.1,0,0,0);
        for(int kind:new int[]{0,1,-1}){
            assert FlightScale.visible(kind,18_000,0);
            assert FlightScale.visible(kind,-10_800,14_400);
            assert !FlightScale.visible(kind,18_000,1);
            assert !FlightScale.visible(kind,0,-18_001);
        }
        assert FlightScale.next(8192)==18_000;
        assert FlightScale.next(18_000)==64;
        MapRowsCheck.main(args);
        TabletLayoutCheck.run();
        for(var w:Weapon.values()){
            boolean ir=w==Weapon.R60||w==Weapon.R73||w==Weapon.MICA||w==Weapon.AIM9||w==Weapon.AIM9X||w==Weapon.R27ET;
            assert w.mode==(ir?Weapon.Mode.IR:(w==Weapon.STORM||w==Weapon.SCALP||w==Weapon.KH69||w==Weapon.KH59M||w==Weapon.KAB500||w==Weapon.KH25||w==Weapon.KH29||w==Weapon.KH31||w==Weapon.AGM65)?Weapon.Mode.XYZ:Weapon.Mode.SARH);
            assert !w.mode.lost(true,false);
            assert w.mode.lost(true,true)==ir;
            assert w.mode.lost(false,false)==(w.mode==Weapon.Mode.SARH);
        }
        var single=new EngineDamage(true);
        assert single.powerLimit()==1.1f;
        single.hit(1,20,true);
        assert single.burning(0)&&!single.burning(1)&&single.powerLimit()==0;
        assert single.extinguish()&&single.imbalance(.8f)==0&&single.powerLimit()<1;
        single.service(100);
        assert single.powerLimit()==1.1f&&!single.needsService();
        var shell=new AirframeDamage();
        for(int i=0;i<32;i++)shell.mark(-1,2,i*.5f-8,10);
        assert shell.marks.length==16;
        assert AirframeDamage.coordinate(shell.marks[0],2)==0;
        assert AirframeDamage.section(2,-.01,4,8)==3;
        assert AirframeDamage.section(5,-2,4,8)==2;
        assert AirframeDamage.section(5,3,2.2,7)==1;
        assert shell.hit(1,23)&&!shell.hit(1,23);
        assert shell.gone(1)&&!shell.gone(0)&&shell.pitchScale()<1;
        var state=new net.minecraft.nbt.CompoundTag();
        shell.save(state);
        var copy=new AirframeDamage();copy.read(state);
        assert copy.lost()==2&&Arrays.equals(copy.marks,shell.marks);
        copy.repair(100);
        assert !copy.needsService();
        var engines=new EngineDamage();
        assert !engines.extinguish()&&engines.powerLimit()==1.1f;
        engines.hit(0,20,true);
        assert engines.burning(0)&&!engines.burning(1)&&engines.powerLimit()==.55f;
        var restored=new EngineDamage();
        restored.restore(0,engines.pack(0));
        assert restored.burning(0)&&restored.health(0)==68;
        int loss=0;
        for(int i=0;i<300;i++)loss+=restored.tick();
        assert loss==30&&!restored.fire()&&restored.offline(0);
        assert engines.extinguish()&&!engines.fire()&&engines.charges==0;
        engines.hit(1,21,true);
        assert !engines.extinguish()&&engines.fire();
        engines.service(100);
        assert !engines.needsService()&&engines.powerLimit()==1.1f;
        engines.hit(0,22,false);
        assert !engines.fire();
        System.out.println("Fire, suppression, persistence, repair OK");
        var radio=new FlightAlerts();
        assert radio.tick(false,false,false,false)==null;
        assert radio.tick(false,false,false,true).equals("radio_g_limit");
        assert radio.tick(true,true,true,true).equals("radio_threat");
        for(int i=1;i<56;i++)assert radio.tick(true,true,true,true)==null;
        assert radio.tick(true,true,true,true).equals("radio_decoy");
        radio.reset();
        assert radio.tick(false,false,true,true).equals("radio_g_limit");
        radio.reset();
        assert radio.tick(false,false,true,false).equals("radio_attack");
        System.out.println("Radio priority and repeat timing OK");
        MapPinCheck.main(args);
        TimelineCheck.main(args);
        FlybyCheck.main(args);
        SonicPassCheck.main(args);
        EngineLightsCheck.main(args);
        CameraStreamCheck.main(args);
        UpgradeCheck.run();
        SortieCheck.run();
        var stores=EnumSet.noneOf(Weapon.class);
        for(int variant=0;variant<FlightBlocks.IDS.length;variant++){
            boolean american=variant==FlightBlocks.F16C||variant==FlightBlocks.F22;
            var layout=Weapon.layout(variant);
            assert layout[Weapon.shortcut(variant,82)]==(variant==7?Weapon.METEOR:american?Weapon.AIM120C:Weapon.R27);
            assert layout[Weapon.shortcut(variant,84)]==(variant==7?Weapon.MICA:american?Weapon.AIM9:variant<4?Weapon.R60:Weapon.R73);
            assert Weapon.shortcut(variant,0)==-1;
            for(int i=0;i<layout.length;i++){
                var w=layout[i];
                stores.add(w);
                int all=Weapon.available(variant,i,0);
                assert Integer.bitCount(all)==Weapon.capacity(variant,i);
                long leftGone=WingDamage.hit(0,0,100),rightGone=WingDamage.hit(0,3,100);
                assert Weapon.available(variant,i,leftGone)==(variant==FlightBlocks.F22?all:all&10);
                assert Weapon.available(variant,i,rightGone)==(variant==FlightBlocks.F22?all:all&5);
                assert Weapon.available(variant,i,leftGone|rightGone)==(variant==FlightBlocks.F22?all:0);
                for(boolean own:new boolean[]{true,false}){
                    var echo=new Avionics.Echo(2,w.echo(),0,0,0,0,!own,own);
                    assert FlightScale.label(echo.mapKind()).equals(w.id);
                    assert (echo.mapKind()<0)==own;
                }
                for(int speed:new int[]{0,230,320,420,450}){
                    for(int n=0;n<Weapon.capacity(variant,i);n+=2){
                        var left=Weapon.mount(variant,i,n,speed);
                        var right=Weapon.mount(variant,i,n+1,speed);
                        double center=variant==FlightBlocks.F22?RaptorBay.center(i):0;
                        assert left.x<center&&Math.abs(left.x+right.x-2*center)<1e-6&&left.y==right.y&&left.z==right.z;
                    }
                }
            }
        }
        assert stores.size()==12&&!stores.contains(Weapon.RAVEN);
        assert Weapon.fromEcho(Weapon.RAVEN.echo())==Weapon.RAVEN&&Weapon.RAVEN.mapCode()==12;
        assert Weapon.R27.airRange()==8000 && Weapon.R73.airRange()==4000;
        assert Weapon.capacity(8,0)==4&&Weapon.capacity(8,1)==2;
        assert Weapon.restoredMask(8,0,2,new int[]{10,1})==10;
        assert Weapon.layout(6)[3]==Weapon.KH69&&Weapon.KH69.foldingCruise();
        assert !java.util.Arrays.asList(Weapon.layout(2)).contains(Weapon.STORM);
        assert Weapon.KAB500.ground()&&!Weapon.KAB500.cruise();
        assert Weapon.KH59M.cruise();
        assert KabMotion.reachable(100,6000d*6000);
        assert !KabMotion.reachable(100,6000d*6000+1);
        assert !KabMotion.reachable(2,100);
        assert KabMotion.reachable(3,5999d*5999+9);
        assert KabMotion.duration(3)==25 && KabMotion.duration(512)==165;
        assert KabMotion.duration(6000)>1900;
        assert KabMotion.sway(0)==0 && KabMotion.sway(5)*KabMotion.sway(17)<0;
        for(int i=120;i<=2000;i++)assert Math.abs(KabMotion.sway(i))<.3f;
        for(int variant=0;variant<FlightBlocks.IDS.length;variant++){
            if(variant!=6)assert !java.util.Arrays.asList(Weapon.layout(variant)).contains(Weapon.KH69);
            assert !java.util.Arrays.asList(Weapon.layout(variant)).contains(Weapon.KAB500);
        }
        assert Weapon.restoredMask(6,3,0,new int[]{3,3,3})==0;
        assert Weapon.restoredMask(6,3,1,new int[]{3,3,3,2})==2;
        assert Weapon.parked(true,0,0,1,0,false);
        assert !Weapon.parked(false,0,0,1,0,false);
        assert !Weapon.parked(true,.003,0,1,0,false);
        assert !Weapon.parked(true,0,.001f,1,0,false);
        assert !Weapon.parked(true,0,0,.85f,0,false);
        assert !Weapon.parked(true,0,0,1,0,true);
        assert Weapon.layout(2)[0]==Weapon.KH59M && Weapon.layout(3)[0]==Weapon.STORM;
        for(int variant=0;variant<FlightBlocks.IDS.length;variant++)
            if(variant!=2)assert !java.util.Arrays.asList(Weapon.layout(variant)).contains(Weapon.KH59M);
        RaptorCheck.run();
        RafaleCheck.run();
        PresentationCheck.run();
        assert Weapon.STORM.ordinal()==4 && Weapon.R27.ordinal()==0;
        assert Cannon.capacity(7)==125&&Cannon.capacity(6)==150;
        for(var w:stores)assert w.echo()!=-6&&Weapon.fromEcho(w.echo())==w;
        assert FlightScale.label(new Avionics.Echo(12,-6,0,0,0,0,false,false).mapKind()).equals("missile");
        for(int side=0;side<2;side++){
            String suffix=side==0?"_l":"_r";
            for(int zone=0;zone<3;zone++){
                String name="move_fb_scar"+zone+"_";
                long damage=WingDamage.hit(0,side*3+zone,30);
                assert !WingDamage.visible(name+"1"+suffix,0,false);
                assert WingDamage.visible(name+"1"+suffix,damage,false);
                assert !WingDamage.visible(name+"2"+suffix,damage,false);
                damage=WingDamage.hit(damage,side*3+zone,30);
                assert !WingDamage.visible(name+"1"+suffix,damage,false);
                assert WingDamage.visible(name+"2"+suffix,damage,false);
                assert WingDamage.worst(damage,1-side)==0;
                assert WingDamage.repair(damage,60)==0;
            }
            long heavy=WingDamage.impact(0,side*3+1,30);
            assert WingDamage.missing(heavy,side)&&!WingDamage.missing(heavy,1-side);
            assert !WingDamage.visible("move_fb_flex"+suffix,heavy,true);
            assert WingDamage.control(heavy,side)==0;
            long bursts=0;
            for(int i=0;i<8;i++)bursts=WingDamage.impact(bursts,side*3+1,8);
            assert WingDamage.missing(bursts,side);
            assert !WingDamage.missing(WingDamage.impact(0,side*3+2,40),side);
            long broken=WingDamage.impact(0,side*3+2,40);
            // The fold carries the middle panel too, so only the end panel goes.
            assert WingDamage.visible("move_fb_fold"+suffix,broken,true);
            assert !WingDamage.visible("move_fb_break"+suffix,broken,false);
            assert WingDamage.visible("move_fb_breakcap"+suffix,broken,false);
            assert !WingDamage.visible("move_fb_breakcap"+suffix,0,false);
        }
        System.out.println("10 armed layouts, "+stores.size()+" available stores, six independent wing sections OK");
    }
}
