package flightblocks;

// Arcade tuning in blocks and ticks. Zero handoff keeps the original lock rules.
enum AirRole {
    R60(3200,8.3,.85,.56,0), R73(4000,9,.94,.68,0),
    AIM9(4400,9.4,.81,.59,0), MICA(5200,9.5,.70,.49,0),
    R27(8000,9.6,.48,.32,0), RAVEN(7600,9.3,.54,.38,65),
    R77(8400,9.7,.60,.42,40), AIM120C(8800,9.9,.52,.35,50),
    METEOR(9600,10,.35,.28,60);

    static final int RELEASE=3;
    final int range,handoff;
    final double speed,boost,turn;
    AirRole(int range,double speed,double boost,double turn,int handoff){
        this.range=range;this.speed=speed;this.boost=boost;this.turn=turn;this.handoff=handoff;
    }
    boolean independent(int age){return handoff>0&&age>=handoff;}
    double pace(int age){return Math.min(speed,2+Math.max(0,age-RELEASE)*boost);}
}
