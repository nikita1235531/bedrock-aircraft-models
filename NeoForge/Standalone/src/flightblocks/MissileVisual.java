package flightblocks;

/** Cosmetic clocks and model-space offsets. No change to a projectile's position or hitbox. */
final class MissileVisual {
    static int ignition(Weapon w){
        if(!w.cruise())return AirRole.RELEASE;
        return switch(w){
            case KH25 -> 9;
            case KH29 -> 13;
            case KH31 -> 8;
            case AGM65 -> 11;
            case KH59M -> 12;
            default -> StormMotion.END_FRAME;
        };
    }
    static int burn(Weapon w){return w.cruise()?160:65;}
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
            case KAB500 -> 0;
        };
    }
    static float height(Weapon w){return w==Weapon.STORM||w==Weapon.SCALP?.051f:0;}
    private static float smooth(float x){
        x=Math.clamp(x,0f,1f);
        return x*x*(3-2*x);
    }
    static float release(Weapon w,float age){
        if(age<=0||w==Weapon.KAB500)return 0;
        // Ground stores already follow a falling path. Only ease the initial rack clearance.
        if(w.foldingCruise())return -.23f*smooth(age/4)*(1-smooth((age-4)/8));
        if(w.ground())return 0;
        float t=age/AirRole.RELEASE;
        return -.4f*smooth(t)*(1-smooth((t-1)/2));
    }
    static float swing(Weapon w,float age){
        if(!w.foldingCruise())return 0;
        float start=w==Weapon.KH69?22:34;
        float duration=w==Weapon.KH69?26:34;
        return StormMotion.swing(40+30*(age-start)/duration);
    }
    static float power(Weapon w,float age){
        if(w==Weapon.KAB500)return 0;
        float t=age-ignition(w);
        return smooth(t/.65f)*smooth((burn(w)-t)/9);
    }
    static float flash(float t){
        if(t<=0||t>=5)return 0;
        return smooth(t/.75f)*(1-smooth((t-.75f)/4.25f));
    }
    static float smoke(float t,int burn){
        if(t<=0||t>=burn+24)return 0;
        return 1-.75f*smooth((t-burn+5)/10)-.25f*smooth((t-burn-5)/19);
    }
}
