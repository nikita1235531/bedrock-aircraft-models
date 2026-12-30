package flightblocks;

/** Cosmetic clocks and model-space offsets. No change to a projectile's position or hitbox. */
final class MissileVisual {
    static int ignition(Weapon w){
        return w==Weapon.KAB500?0:MissileProfile.of(w).ignition();
    }
    /** Between two stages the motor is dark. */
    static boolean pause(Weapon w,float lit){return w!=Weapon.KAB500&&lit>=0&&MissileProfile.of(w).pause((int)lit);}
    static int burn(Weapon w){return w==Weapon.KAB500?0:MissileProfile.of(w).burn();}
    /** Turbojets and ramjets keep a steady plume after the smoky start. */
    static boolean sustained(Weapon w){return w!=Weapon.KAB500&&(MissileProfile.of(w).jet()||MissileProfile.of(w).sustain()>0);}
    /** Ticks before ignition in which the gas jets of a Tor round tip it over. */
    static final int THRUSTER=6;
    /** Lean of the drawn Tor round towards its target in degrees. It fades while the round itself comes round. */
    static float lean(Weapon w,float lit){
        if(w!=Weapon.M9338||lit<=-THRUSTER||lit>=9)return 0;
        return 26*(lit<0?smooth((lit+THRUSTER)/THRUSTER):smooth(1-lit/9));
    }
    // Aft face of each mesh in blocks, measured from the model origin.
    static float nozzle(Weapon w){
        return switch(w){
            case R60 -> 1.063f;
            case R73 -> 1.344f;
            case R27,R27ER,R27ET -> 1.688f;
            case R77,R771 -> 1.594f;
            case AIM9,AIM9X -> 1.47f;
            case AIM120C,AIM120D -> 1.825f;
            case MICA,MICA_EM -> 1.54f;
            case METEOR -> 1.83f;
            case RAVEN -> 1.67f;
            case STORM,SCALP -> 2.64f;
            case KH69 -> 2.10f;
            case KH25,KH29,KH31,KH59M,AGM65 -> 2.121f;
            case M9317 -> 2.775f;
            case E57E6 -> 1.58f;
            case M9338 -> 1.47f;
            case KAB500 -> 0;
        };
    }
    static float height(Weapon w){return w==Weapon.STORM||w==Weapon.SCALP?.051f:0;}
    private static float smooth(float x){
        x=Math.clamp(x,0f,1f);
        return x*x*(3-2*x);
    }
    static float release(Weapon w,float age){
        if(age<=0||w==Weapon.KAB500||w.station())return 0;
        // The flight path already falls away from the rack. Only ease the first frames.
        return -.16f*smooth(age/3)*(1-smooth((age-3)/7));
    }
    static float swing(Weapon w,float age){
        if(!w.foldingCruise())return 0;
        float start=2;
        float duration=w==Weapon.KH69?11:15;
        return StormMotion.swing(40+30*(age-start)/duration);
    }
    static float flash(float t){
        if(t<=0||t>=5)return 0;
        return smooth(t/.75f)*(1-smooth((t-.75f)/4.25f));
    }
}
