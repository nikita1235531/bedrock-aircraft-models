package flightblocks;

// Arcade tuning in blocks and ticks. Zero handoff keeps the original lock rules.
enum AirRole {
    R27ET(6000,9.3,.51,.39,0), R771(8600,9.8,.57,.41,37),
    R27ER(8300,9.7,.46,.30,0), AIM9X(4600,9.4,.86,.66,0),
    AIM120D(9100,10,.5,.34,46), MICA_EM(6900,9.5,.64,.46,32),
    R60(3200,8.3,.85,.56,0), R73(4000,9,.94,.68,0),
    AIM9(4400,9.4,.81,.59,0), MICA(5200,9.5,.70,.49,0),
    R27(8000,9.6,.48,.32,0), RAVEN(7600,9.3,.54,.38,65),
    R77(8400,9.7,.60,.42,40), AIM120C(8800,9.9,.52,.35,50),
    METEOR(9600,10,.35,.28,60),
    // The launcher guides these all the way, so they never go independent.
    M9317(12500,10.2,.42,.34,0), E57E6(12500,11.4,1.1,.6,0),
    M9338(12500,9.8,.9,.6,0);

    static final int RELEASE=3;
    final int range,handoff;
    final double speed,boost,turn;
    AirRole(int range,double speed,double boost,double turn,int handoff){
        this.range=range;this.speed=speed;this.boost=boost;this.turn=turn;this.handoff=handoff;
    }
    boolean independent(int age){return handoff>0&&age>=handoff;}
    double pace(int age){return Math.min(speed,2+Math.max(0,age-RELEASE)*boost);}
}
