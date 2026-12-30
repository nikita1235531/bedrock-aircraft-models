package flightblocks;

/** Course of a fuel fire: how long it takes, and what puts it out. */
final class BlazeCheck {
    private static int burn(double speed,float leak,int limit){
        var b=new Blaze();b.ignite(Blaze.LEFT);b.leak[Blaze.LEFT]=leak;
        for(int t=1;t<=limit;t++){b.tick(speed,true,false,()->1);if(!b.burning(Blaze.LEFT))return -t;if(b.fire[Blaze.LEFT]>=100)return t;}
        return limit;
    }
    static void run(){
        int small=burn(3,12,2000),large=burn(3,80,2000);
        assert small>large&&large>150&&small<700:small+" "+large;
        // A dive blows a young flame off, level flight does not.
        assert burn(5.6,20,2000)<0:"a dive must help";
        assert burn(3.9,20,2000)>0;
        var grown=new Blaze();grown.ignite(Blaze.RIGHT);grown.fire[Blaze.RIGHT]=90;grown.leak[Blaze.RIGHT]=60;
        for(int t=0;t<40;t++)grown.tick(5.2,true,false,()->1);
        assert grown.burning(Blaze.RIGHT):"a grown fire is not blown off at once";
        // The body explodes after a while, an empty aircraft burns out.
        var body=new Blaze();body.ignite(Blaze.BODY);body.leak[Blaze.BODY]=60;
        int t=0;while(!body.tick(3,true,false,()->1)&&t<3000)t++;
        assert t>300&&t<900:t;
        var dry=new Blaze();dry.ignite(Blaze.BODY);dry.fire[Blaze.BODY]=60;
        for(int i=0;i<80;i++)dry.tick(3,false,false,()->1);
        assert !dry.burning();
        // Rifle rounds seldom light a tank, a cannon shell often does.
        var rng=new java.util.Random(5);int light=0,heavy=0;
        for(int i=0;i<4000;i++){var a=new Blaze();a.hit(0,3,true,rng::nextDouble);if(a.burning())light++;var c=new Blaze();c.hit(0,20,true,rng::nextDouble);if(c.burning())heavy++;}
        assert light<4000*.10&&heavy>4000*.25&&heavy<4000*.6:light+" "+heavy;
        var copy=new Blaze();for(int i=0;i<3;i++)copy.restore(i,grown.pack(i));
        assert copy.burning(Blaze.RIGHT)&&!copy.burning(Blaze.LEFT)&&Math.abs(copy.leak[1]-grown.leak[1])<1;
        System.out.printf("fire: small leak %.0f s, large %.0f s, body explodes after %.0f s, ignition %.0f%% / %.0f%%%n",small/20.,large/20.,t/20.,light/40.,heavy/40.);
    }
}
