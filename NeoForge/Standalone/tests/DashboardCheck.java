package flightblocks;

/** Drives a made-up vehicle through start, run, turn, stop and damage, and reads the panel. */
final class DashboardCheck {
    private static Dashboard.State at(boolean run,double speed,double turn,int health,int lift,double ammo){
        return new Dashboard.State(run,speed,turn,.74,0,health,lift,lift==40,ammo);
    }
    static void run(){
        var d=new Dashboard();
        long t=0;
        for(int i=0;i<200;i++)d.tick(at(false,0,0,100,0,1),t++);
        assert d.needle[Dashboard.SPEED]<.01&&d.needle[Dashboard.REVS]<.01&&d.needle[Dashboard.OIL]<.01:"cold panel";
        assert d.needle[Dashboard.HULL]>.98&&d.lamps==0:"lamps "+d.lamps;
        for(int i=0;i<200;i++)d.tick(at(true,0,0,100,0,1),t++);
        float idle=d.needle[Dashboard.REVS],cold=d.needle[Dashboard.HEAT];
        assert idle>.12&&idle<.3&&d.needle[Dashboard.OIL]>.3&&d.lit(4,false)&&d.lit(0,true):"idle "+idle;
        double top=0,fall=0,before=0;
        for(int i=0;i<400;i++){
            d.tick(at(true,Math.min(.70,i*.0035),0,100,0,1),t++);
            top=Math.max(top,d.needle[Dashboard.REVS]);
            fall=Math.max(fall,before-d.needle[Dashboard.REVS]);
            before=d.needle[Dashboard.REVS];
        }
        // 0.70 blocks per tick is 50 km/h on a dial that ends at 70.
        assert Math.abs(d.needle[Dashboard.SPEED]-.72)<.01:d.needle[Dashboard.SPEED];
        assert top>idle+.25&&fall>.01:"gears "+top+" "+fall;
        assert d.needle[Dashboard.HEAT]>cold&&d.gas>.2&&d.brake<.05;
        for(int i=0;i<20;i++)d.tick(at(true,.70-i*.03,0,100,0,1),t++);
        assert d.brake>.8&&d.gas<.05&&d.lit(5,false):"brake "+d.brake;
        for(int i=0;i<40;i++)d.tick(at(true,0,.04,100,0,1),t++);
        assert d.right>.8&&d.left<.05:"turning right pulls the right lever";
        for(int i=0;i<200;i++)d.tick(at(true,-.1,0,15,40,0),t++);
        assert d.reverse>.95&&d.lit(0,false)&&d.lit(1,false)&&d.lit(2,false)&&d.lit(3,false)&&d.lit(1,true)&&d.lit(3,true);
        assert !d.lit(6,false)&&!d.lit(4,true);
        for(int i=0;i<Dashboard.NEEDLES;i++)assert d.needle[i]>=0&&d.needle[i]<=1&&d.angle(i,.5f)<=0&&d.angle(i,.5f)>-4.72:i;
        System.out.println("Panel: idle, five gears, brakes, track levers and lamps OK");
    }
}
