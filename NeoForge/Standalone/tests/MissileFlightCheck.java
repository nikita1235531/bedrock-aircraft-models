package flightblocks;

import net.minecraft.world.phys.Vec3;

/** Runs the real flight model of every missile without a game world. */
final class MissileFlightCheck {
    private static final MissileFlight.Terrain FLAT=(x,z)->64;
    private static final MissileFlight.Terrain HILLS=(x,z)->64+42*Math.pow(Math.sin(z/95.),2)+18*Math.pow(Math.sin(x/61.),2);
    private static final MissileFlight.Terrain CLIFF=(x,z)->z>420&&z<520?150:64;

    static void run(){
        profiles();
        intercepts();
        energy();
        surface();
        decoys();
        doppler();
        traits();
    }
    private static void profiles(){
        for(Weapon w:Weapon.values()){
            if(w==Weapon.KAB500){assert MissileProfile.of(w)==null;continue;}
            var p=MissileProfile.of(w);
            assert p.air()!=w.ground():w;
            assert p.jet()==(w.foldingCruise()||w==Weapon.KH59M):w;
            assert p.ignition()<=20:w;
        }
        // A data pack may set its own range, the built-in one stays otherwise.
        assert MissileProfile.of(Weapon.R73).range()==0&&Weapon.R73.airRange()==Weapon.R73.role().range;
        assert MissileProfile.parse(Weapon.R73,com.google.gson.JsonParser.parseString("{\"mode\":\"air\",\"range\":900}").getAsJsonObject()).range()==900;
        for(String bad:new String[]{"{\"mode\":\"air\",\"turn\":99}","{\"mode\":\"air\",\"trun\":9}","{\"mode\":\"cruise\"}","{\"mode\":\"air\",\"top\":\"NaN\"}"}){
            boolean refused=false;
            try{MissileProfile.parse(Weapon.R73,com.google.gson.JsonParser.parseString(bad).getAsJsonObject());}
            catch(RuntimeException ex){refused=true;}
            assert refused:bad;
        }
    }
    /** Closest distance to a target that flies the given way. */
    private static double chase(Weapon w,Vec3 target,double heading,double speed,double turn,boolean lead){
        var p=MissileProfile.of(w);
        var f=new MissileFlight(p,new Vec3(0,150,0),new Vec3(0,0,1),new Vec3(0,0,3),w.airRange());
        double best=Double.MAX_VALUE;
        for(int i=0;i<1800&&f.travelled<w.airRange()&&!f.exhausted();i++){
            heading+=Math.toRadians(turn);
            Vec3 v=new Vec3(Math.sin(heading)*speed,0,Math.cos(heading)*speed),from=f.pos;
            target=target.add(v);
            f.air(target.subtract(v),lead?v:Vec3.ZERO);
            Vec3 a=from.add(v),d=f.pos.subtract(a);
            double t=Math.clamp(target.subtract(a).dot(d)/Math.max(1e-9,d.lengthSqr()),0,1);
            best=Math.min(best,a.add(d.scale(t)).distanceTo(target));
            assert Double.isFinite(f.speed)&&Math.abs(f.nose.length()-1)<1e-6;
            if(best<2.5)return best;
        }
        return best;
    }
    private static void intercepts(){
        for(Weapon w:Weapon.values()){
            if(w.ground())continue;
            // Head-on, crossing and tail chase at a third of the range, then a steady turn.
            double r=w.airRange()*.33;
            assert chase(w,new Vec3(0,170,r),Math.PI,3.3,0,true)<2.5:w+" head-on";
            assert chase(w,new Vec3(r*.3,120,r*.8),Math.PI/2,3.3,0,true)<2.5:w+" crossing "+chase(w,new Vec3(r*.3,120,r*.8),Math.PI/2,3.3,0,true);
            assert chase(w,new Vec3(0,150,r*.6),0,3.3,0,true)<2.5:w+" tail";
            assert chase(w,new Vec3(40,150,420),1,3.2,1.6,true)<2.5:w+" turning";
            // A receding jet beyond the kinematic range stays safe.
            assert chase(w,new Vec3(0,150,w.airRange()*.97),0,3.4,0,true)>2.5:w+" beyond range";
        }
    }
    private static void energy(){
        var p=MissileProfile.of(Weapon.AIM120C);
        var straight=new MissileFlight(p,Vec3.ZERO,new Vec3(0,0,1),new Vec3(0,0,3),Weapon.AIM120C.airRange());
        var turning=new MissileFlight(p,Vec3.ZERO,new Vec3(0,0,1),new Vec3(0,0,3),Weapon.AIM120C.airRange());
        double peak=0;
        for(int i=0;i<220;i++){
            straight.air(straight.pos.add(straight.nose.scale(400)),Vec3.ZERO);
            Vec3 n=turning.nose;
            turning.air(turning.pos.add(new Vec3(n.z,0,-n.x).scale(300)),Vec3.ZERO);
            peak=Math.max(peak,straight.speed);
            if(i==1)assert straight.lit<0;
            if(i==p.ignition())assert straight.lit>=0;
        }
        assert Math.abs(peak-p.top())<.2:peak;
        assert straight.speed<peak&&turning.speed<straight.speed*.8:turning.speed+" "+straight.speed;
        // Every round has its own top speed, except the twins that share an airframe.
        var seen=new java.util.HashMap<Double,Weapon>();
        for(Weapon w:Weapon.values())if(MissileProfile.of(w)!=null){
            var other=seen.put(MissileProfile.of(w).top(),w);
            assert other==null:w+" "+other;
        }
        assert MissileProfile.of(Weapon.STORM).top()*2<MissileProfile.of(Weapon.METEOR).top();
        assert MissileFlight.density(63)==1&&MissileFlight.density(500)<.7;
        // Same shot high up, climbing and diving: thin air carries further, a climb costs speed, a dive keeps it.
        double low=spent(100,0),high=spent(500,0),climb=spent(100,.45),dive=spent(500,-.45),level=spent(500,0);
        assert high>low*1.05:high+" "+low;
        assert climb<low&&dive>climb:climb+" "+low+" "+dive+" "+level;
        // Lift limits a slow round, the airframe limits a fast one.
        var slow=new MissileFlight(p,new Vec3(0,100,0),new Vec3(0,0,1),new Vec3(0,0,3),Weapon.AIM120C.airRange());
        double[] rate=new double[3];
        for(int i=0;i<3;i++){slow.speed=p.top()*new double[]{.3,.8,1}[i];rate[i]=slow.agility();}
        assert rate[0]<rate[1]*.6&&rate[2]<rate[1]&&rate[2]>rate[1]*.7;
        Vec3 meet=MissileFlight.intercept(Vec3.ZERO,8,new Vec3(0,0,80),new Vec3(3,0,0));
        assert Math.abs(meet.length()/8-meet.x/3)<1e-6&&meet.x>0;
    }
    /** Speed left 140 ticks after a straight shot at the given height and climb. */
    private static double spent(double y,double slope){
        var f=new MissileFlight(MissileProfile.of(Weapon.AIM120C),new Vec3(0,y,0),new Vec3(0,slope,1),new Vec3(0,slope*3,3),Weapon.AIM120C.airRange());
        for(int i=0;i<140;i++)f.air(f.pos.add(f.nose.scale(400)),Vec3.ZERO);
        return f.speed;
    }
    private static void surface(){
        for(Weapon w:Weapon.values()){
            if(!w.cruise())continue;
            var p=MissileProfile.of(w);
            for(var terrain:new MissileFlight.Terrain[]{FLAT,HILLS,CLIFF})
                for(double range:new double[]{220,900,2600})
                    for(double yaw:new double[]{0,.16,-1.4,2.9}){
                        double ty=terrain.height(Math.sin(yaw)*range,Math.cos(yaw)*range);
                        Vec3 goal=new Vec3(Math.sin(yaw)*range,ty+.5,Math.cos(yaw)*range);
                        var f=new MissileFlight(p,new Vec3(0,Math.max(64+p.clearance()+4,130),0),new Vec3(.02,-.3,1),new Vec3(0,-.6,3),0);
                        String name=w+" range "+range+" yaw "+yaw+" terrain "+(terrain==FLAT?"flat":terrain==HILLS?"hills":"cliff");
                        double before=f.pos.y;
                        double low=Double.MAX_VALUE,high=0,sum=0;
                        int n=0;
                        boolean hit=false;
                        for(int i=0;i<4000&&!hit;i++){
                            Vec3 from=f.pos;
                            f.ground(goal,terrain);
                            if(f.age==p.ignition())assert before-f.pos.y<14&&before-f.pos.y>.5:name+" drop "+(before-f.pos.y);
                            Vec3 d=f.pos.subtract(from);
                            double t=Math.clamp(goal.subtract(from).dot(d)/Math.max(1e-9,d.lengthSqr()),0,1);
                            hit=from.add(d.scale(t)).distanceTo(goal)<1.6;
                            double agl=f.pos.y-terrain.height(f.pos.x,f.pos.z);
                            if(!f.terminal&&!hit)assert agl>1:name+" hits terrain at "+f.pos;
                            else if(!hit&&f.pos.distanceTo(goal)>14)assert agl>0:name+" dives short at "+f.pos;
                            if(p.jet()&&i>140&&!f.terminal&&f.pos.distanceTo(goal)>220){low=Math.min(low,agl);high=Math.max(high,agl);sum+=agl;n++;}
                        }
                        assert hit:name+" missed, ends at "+f.pos;
                        if(n>40&&terrain!=CLIFF)assert low>3&&sum/n<60:name+" height "+low+" mean "+sum/n+" max "+high;
                    }
            // Unloaded land must not end the flight.
            var blind=new MissileFlight(p,new Vec3(0,130,0),new Vec3(0,0,1),new Vec3(0,0,3),0);
            boolean hit=false;
            for(int i=0;i<4000&&!hit;i++){blind.ground(new Vec3(0,64,1500),(x,z)->z>300&&z<1400?Double.NaN:64);hit=blind.pos.distanceTo(new Vec3(0,64,1500))<9;}
            assert hit:w+" blind";
        }
    }
    /** The features that set the rounds apart must show in the flight, not only in the file. */
    private static void traits(){
        // Jet vanes: a slow R-73 turns at once, an AIM-9 of the same speed has to gather way.
        double vane=swung(Weapon.R73),fin=swung(Weapon.AIM9);
        assert vane>fin*1.3:vane+" "+fin;
        // A heavy round slides: its path lags the nose longer than that of a light one.
        assert slide(Weapon.R27ER)>slide(Weapon.R60)*2:slide(Weapon.R27ER)+" "+slide(Weapon.R60);
        // Two stages: strong start, then a softer push. The Kh-31 pauses before its ramjet lights.
        assert push(Weapon.R27ER,10)>1.6*push(Weapon.R27ER,60);
        var ram=MissileProfile.of(Weapon.KH31);
        assert ram.pause(ram.traits().stage())&&!ram.pause(ram.traits().stage()-1)&&push(Weapon.KH31,ram.traits().stage()+2)<=0;
        // Storm Shadow falls on its target, the camera guided Kh-59M comes in flat.
        double storm=dive(Weapon.STORM),tv=dive(Weapon.KH59M);
        assert storm>45&&tv<40&&storm>tv+20:storm+" "+tv;
        // Every cruise missile has a manner of its own: height of the run, pace, how sharply it turns and lays over.
        var low=MissileProfile.of(Weapon.KH69);var high=MissileProfile.of(Weapon.KH59M);var heavy=MissileProfile.of(Weapon.STORM);
        assert low.height()*2<high.height()&&high.top()>low.top()&&low.top()>heavy.top(); // real order: 1080, 1000 and 950 km/h
        assert low.turn()>heavy.turn()*1.4&&Weapon.KH69.lean()>Weapon.STORM.lean()*1.5f;
        for(Weapon w:Weapon.values())if(w.ground()&&w.cruise())assert MissileSound.jet(w).startsWith("missile_")&&MissileSound.start(w).startsWith("missile_");
        // A Meteor saves its ramjet for the end.
        assert MissileProfile.of(Weapon.METEOR).traits().reserve()<1;
    }
    private static MissileFlight shot(Weapon w,double speed){
        return new MissileFlight(MissileProfile.of(w),new Vec3(0,120,0),new Vec3(0,0,1),new Vec3(0,0,speed),w.airRange());
    }
    private static double swung(Weapon w){
        var f=shot(w,1.2);
        for(int i=0;i<8;i++)f.air(f.pos.add(400,0,0),Vec3.ZERO);
        return Math.toDegrees(Math.atan2(f.nose.x,f.nose.z));
    }
    private static double slide(Weapon w){
        var f=shot(w,3);double most=0;
        for(int i=0;i<60;i++){Vec3 n=f.nose;f.air(f.pos.add(new Vec3(n.z,0,-n.x).scale(300)),Vec3.ZERO);most=Math.max(most,Math.acos(Math.min(1,f.path.dot(f.nose)))/Math.toRadians(Math.max(.1,f.agility())));}
        return most;
    }
    private static double push(Weapon w,int lit){
        var f=shot(w,3);double before=0;
        for(int i=0;i<=MissileProfile.of(w).ignition()+lit;i++){
            before=f.speed;
            if(w.ground())f.ground(new Vec3(0,64,2600),FLAT);else f.air(f.pos.add(f.nose.scale(900)),Vec3.ZERO);
        }
        return f.speed-before;
    }
    private static double dive(Weapon w){
        var f=shot(w,3);Vec3 goal=new Vec3(0,64.5,1500);double steep=0;
        for(int i=0;i<2000&&f.pos.distanceTo(goal)>8;i++){f.ground(goal,FLAT);steep=Math.max(steep,-Math.toDegrees(Math.asin(f.nose.y)));}
        return steep;
    }
    private static void decoys(){
        Vec3 nose=new Vec3(0,0,1),tail=new Vec3(0,0,3),cross=new Vec3(3,0,0);
        for(double r:new double[]{0,.3,.72,1})for(double d:new double[]{10,80,400}){
            double a=MissileFlight.seduction(r,d,nose,tail),b=MissileFlight.seduction(r,d,nose,cross);
            assert a>=0&&b<=.95&&b>=a;
        }
        assert MissileFlight.seduction(1,400,nose,cross)==0;
        assert MissileFlight.seduction(MissileProfile.of(Weapon.R60).flareResistance(),300,nose,cross)
            >2*MissileFlight.seduction(MissileProfile.of(Weapon.AIM9X).flareResistance(),300,nose,cross);
        assert MissileFlight.seduction(.25,20,nose,cross)<.5*MissileFlight.seduction(.25,300,nose,cross);
    }
    private static void doppler(){
        assert MissileSound.doppler(0,0)==1;
        assert MissileSound.doppler(8.5,0)<1.4&&MissileSound.doppler(8.5,0)>1.3&&MissileSound.doppler(-9,0)<.8;
        assert MissileSound.doppler(4,0)>MissileSound.doppler(2,0)&&MissileSound.doppler(0,3)>1&&MissileSound.doppler(0,-3)<1;
        // A round and a listener that fly together hear no shift.
        assert Math.abs(MissileSound.doppler(3,-3)-1)<1e-6;
        assert MissileSound.delay(170)==10;
        for(double d=0;d<700;d+=5){
            assert MissileSound.near(d)>=MissileSound.near(d+5);
            assert MissileSound.far(d)>=0&&MissileSound.far(d)<=1;
        }
        assert MissileSound.near(0)==1&&MissileSound.far(620)==0;
    }
    public static void main(String[] args){run();System.out.println("Missile flight OK");}
}
