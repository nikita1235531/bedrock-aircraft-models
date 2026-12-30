package flightblocks;

final class FlightScale {
    static final int AIR=18_000, STORES=AIR;
    static final int MARK=40_000;
    static int mapRadius(Weapon store){return store==Weapon.SCALP?MARK:128;}
    static int pinRange(int variant){
        Weapon[] slots=Weapon.layout(variant);
        for(int i=0;i<slots.length;i++){
            if(slots[i].cruise()||Weapon.alternate(variant,i).cruise())return MARK;
        }
        return STORES;
    }
    // Fit a ground pin independently of the contact detection range.
    static int radarScale(int manual,double dx,double dz){
        double distance=Math.hypot(dx,dz);
        int scale=manual;
        while(scale<distance&&scale<MARK){
            int larger=next(scale);
            scale=larger>scale?larger:MARK;
        }
        return scale;
    }
    static double routeRadius(double dx,double dz){
        return Math.max(128,.58*Math.max(Math.abs(dx),Math.abs(dz)));
    }
    static boolean pin(int variant,double dx,double dz){
        double r=pinRange(variant);
        return dx*dx+dz*dz<=r*r;
    }
    static final int HUD_RANGE = 2000;

    static boolean hudRange(double distanceSquared) {
        return distanceSquared <= (double) HUD_RANGE * HUD_RANGE;
    }
    static int next(int r){
        return switch(r){
            case 64,128,256,512,1024,2048,4096 -> r*2;
            case 8192 -> AIR;
            default -> 64;
        };
    }
    static int kmh(double perTick){return (int)Math.round(perTick*72);}
    static int knots(double perTick){return (int)Math.round(perTick*72/1.852);}
    static int limit(boolean shortRange){return shortRange?4000:8000;}
    static boolean visible(int kind,double dx,double dz){
        int max=kind==0?AIR:STORES;
        return dx*dx+dz*dz<=max*(double)max;
    }
    static String label(int kind){
        return switch(Math.abs(kind)){case 1->"r27";case 2->"r73";case 5->"r77";case 6->"r60";case 7->"scalp_eg";case 8->"meteor";case 9->"mica_ir";case 10->"aim120c";case 11->"aim9";case 12->"raven";case 13->"kh59m";case 14->"kab500";case 15->"r27et";case 16->"r771";case 17->"r27er";case 18->"kh29";case 19->"kh31";case 20->"aim9x";case 21->"agm65";case 22->"aim120d";case 23->"mica_em";case 24->"kh25";case 25->"kh69";case 26->"9m317";case 27->"57e6";case 28->"9m338";case 4->"missile";default->"storm_shadow";};
    }
}
