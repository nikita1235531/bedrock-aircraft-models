package flightblocks;

/** Client art direction. Lengths in blocks and animation times in ticks, never propulsion data. */
enum MotorStyle {
    //        flash,    jet,       wake,     flash size/time, radius/length, opacity, spread, life, lift
    R27      (F.BLOOM, J.CONE,    W.ROLL,     36,5,  95,185, 90,24,37,18),
    R60      (F.PIN,   J.NEEDLE,  W.BROKEN,   18,3,  48, 96, 48,13,16,24),
    R73      (F.STAR,  J.CONE,    W.CURL,     25,4,  73,137, 67,21,24,21),
    R77      (F.DISC,  J.CELLS,   W.THREAD,   31,4,  80,159, 44,12,22,10),
    STORM    (F.SOFT,  J.HAZE,    W.PUFF,     15,8, 118,124, 26,20,19,14),
    SCALP    (F.SOFT,  J.HAZE,    W.CURL,     12,6, 105, 94, 19,15,14,21),
    METEOR   (F.STAR,  J.TRANSIT, W.BROKEN,   39,5,  91,193, 42,20,25,11),
    MICA     (F.PIN,   J.CONE,    W.THREAD,   21,3,  58,131, 41,11,18,14),
    AIM120C  (F.DISC,  J.NEEDLE,  W.BROKEN,   26,4,  63,148, 29,14,15,10),
    AIM9     (F.BLOOM, J.NEEDLE,  W.CURL,     24,4,  64,123, 76,18,28,21),
    RAVEN    (F.DOUBLE,J.CELLS,   W.CURL,     30,6,  77,174, 53,15,30,16),
    KH59M    (F.DOUBLE,J.TRANSIT, W.PUFF,     43,7, 126,181, 85,33,40,25),
    R27ET    (F.STAR,  J.NEEDLE,  W.ROLL,     34,4,  88,209, 81,22,33,15),
    R771     (F.PIN,   J.CELLS,   W.BROKEN,   28,5,  69,180, 34,16,19,19),
    R27ER    (F.DOUBLE,J.CONE,    W.THREAD,   41,7, 109,240, 98,19,42,12),
    KH29     (F.BLOOM, J.BELL,    W.ROLL,     59,8, 167,216,100,42,46,29),
    KH31     (F.DISC,  J.TRANSIT, W.ROLL,     48,6, 135,253, 71,30,34,18),
    AIM9X    (F.PIN,   J.NEEDLE,  W.PUFF,     16,3,  45, 80, 18,10,12, 9),
    AGM65    (F.STAR,  J.BELL,    W.PUFF,     52,6, 141,168, 96,36,39,32),
    AIM120D  (F.PIN,   J.CELLS,   W.THREAD,   19,3,  55,112, 22, 9,13, 8),
    MICA_EM  (F.DISC,  J.CONE,    W.BROKEN,   23,4,  65,140, 50,16,21,17),
    KH25     (F.DOUBLE,J.BELL,    W.CURL,     37,5, 102,152, 84,26,32,28),
    KH69     (F.SOFT,  J.HAZE,    W.BROKEN,   18,5,  92,151, 23,13,16,11);

    enum F { PIN, DISC, STAR, BLOOM, DOUBLE, SOFT }
    enum J { NEEDLE, CONE, CELLS, BELL, TRANSIT, HAZE }
    enum W { THREAD, CURL, ROLL, PUFF, BROKEN }
    final F flash;
    final J jet;
    final W wake;
    final int duration, life;
    final float size, radius, length, density, spread, lift;

    MotorStyle(F flash,J jet,W wake,int size,int duration,int radius,int length,int density,int spread,int life,int lift){
        this.flash=flash;
        this.jet=jet;
        this.wake=wake;
        this.size=size*.01f;
        this.duration=duration;
        this.radius=radius*.001f;
        this.length=length*.01f;
        this.density=density*.01f;
        this.spread=spread*.001f;
        this.life=life;
        this.lift=lift*.001f;
    }

    private static final MotorStyle[] styles=new MotorStyle[Weapon.values().length];
    static {
        for(var s:values())styles[Weapon.valueOf(s.name()).ordinal()]=s;
    }
    static MotorStyle of(Weapon w){return styles[w.ordinal()];} // null for the unpowered bomb

    float flame(float t){
        return switch(jet){
            case HAZE -> 0;
            case TRANSIT -> Math.clamp((18-t)/10,0f,1f);
            default -> 1;
        };
    }
    float smoke(float t,int burn){
        float base=MissileVisual.smoke(t,burn)*density;
        if(jet==J.HAZE)return base*Math.max(0,1-t/(duration*2));
        if(jet==J.TRANSIT)base*=flame(t);
        return switch(wake){
            case BROKEN -> base*Math.max(0,(float)Math.cos(t*.56));
            case PUFF -> base*(.6f+.4f*(float)Math.cos(t*.88));
            default -> base;
        };
    }
}
