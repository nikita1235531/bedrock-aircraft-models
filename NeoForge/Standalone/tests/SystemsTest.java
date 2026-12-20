package flightblocks;

import java.util.*;

public final class SystemsTest {
    public static void main(String[] args) throws Exception {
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
        MapPinCheck.main(args);
        TimelineCheck.main(args);
        FlybyCheck.main(args);
        SonicPassCheck.main(args);
        EngineLightsCheck.main(args);
        CameraStreamCheck.main(args);
        PerspectiveCheck.run();
        var stores=EnumSet.noneOf(Weapon.class);
        for(int variant=0;variant<7;variant++){
            var layout=Weapon.layout(variant);
            for(int i=0;i<layout.length;i++){
                var w=layout[i];
                stores.add(w);
                int all=Weapon.available(variant,i,0);
                assert Integer.bitCount(all)==Weapon.capacity(variant,i);
                long leftGone=WingDamage.hit(0,0,100),rightGone=WingDamage.hit(0,3,100);
                assert Weapon.available(variant,i,leftGone)==(all&10);
                assert Weapon.available(variant,i,rightGone)==(all&5);
                assert Weapon.available(variant,i,leftGone|rightGone)==0;
                for(boolean own:new boolean[]{true,false}){
                    var echo=new Avionics.Echo(2,-1-w.ordinal(),0,0,0,0,!own,own);
                    assert FlightScale.label(echo.mapKind()).equals(w.id);
                    assert (echo.mapKind()<0)==own;
                }
                for(int speed:new int[]{0,230,320,420,450}){
                    for(int n=0;n<Weapon.capacity(variant,i);n+=2){
                        var left=Weapon.mount(variant,i,n,speed);
                        var right=Weapon.mount(variant,i,n+1,speed);
                        assert left.x<0&&left.x==-right.x&&left.y==right.y&&left.z==right.z;
                    }
                }
            }
        }
        assert stores.size()==5;
        assert FlightScale.label(new Avionics.Echo(12,-6,0,0,0,0,false,false).mapKind()).equals("amw_missile");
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
            long broken=WingDamage.hit(0,side*3+2,100);
            assert !WingDamage.visible("move_fb_fold"+suffix,broken,true);
            assert !WingDamage.visible("move_fb_break"+suffix,broken,false);
            assert WingDamage.visible("move_fb_breakcap"+suffix,broken,false);
            assert !WingDamage.visible("move_fb_breakcap"+suffix,0,false);
        }
        System.out.println("7 layouts, 5 AMW stores, six independent wing sections OK");
    }
}
