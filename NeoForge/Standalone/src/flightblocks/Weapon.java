package flightblocks;

import net.minecraft.world.phys.Vec3;

enum Weapon {
    // Keep ordinals stable for entity registrations, saves and map packets.
    R27("r27","Р-27",Mode.SARH),R60("r60","Р-60",Mode.IR),R73("r73","Р-73",Mode.IR),
    R77("r77","Р-77",Mode.SARH),STORM("storm_shadow","Storm Shadow",Mode.XYZ),
    SCALP("scalp_eg","SCALP EG",Mode.XYZ),METEOR("meteor","Meteor",Mode.SARH),
    MICA("mica_ir","MICA IR",Mode.IR),
    AIM120C("aim120c","AIM-120C",Mode.SARH),AIM9("aim9","AIM-9",Mode.IR),RAVEN("raven","Raven",Mode.SARH),
    KH59M("kh59m","Х-59М",Mode.XYZ),KAB500("kab500","КАБ-500С",Mode.XYZ),
    R27ET("r27et","Р-27ЭТ",Mode.IR),
    R771("r771","Р-77-1",Mode.SARH),
    R27ER("r27er","Р-27ЭР",Mode.SARH),
    KH29("kh29","Х-29",Mode.XYZ),
    KH31("kh31","Х-31",Mode.XYZ),
    AIM9X("aim9x","AIM-9X",Mode.IR),
    AGM65("agm65","AGM-65",Mode.XYZ),
    AIM120D("aim120d","AIM-120D",Mode.SARH),
    MICA_EM("mica_em","MICA EM",Mode.SARH),
    KH25("kh25","Х-25",Mode.XYZ), KH69("kh69","Х-69",Mode.XYZ),
    // Rounds of the ground launchers. No aircraft carries them.
    M9317("9m317","9М317",Mode.SARH), E57E6("57e6","57Э6",Mode.SARH), M9338("9m338","9М338",Mode.SARH);

    net.minecraft.resources.ResourceLocation itemId(){
        return FlightBlocks.id(id);
    }
    private final AirRole role;
    AirRole role(){return role;}
    /** Degrees per tick around the long axis. Only slim, light rounds spin. */
    float spin(){
        return switch(this){
            case E57E6 -> 27;
            case R60 -> 15;
            case AIM9 -> 11;
            case R73,AIM9X -> 8;
            case MICA,MICA_EM -> 6;
            default -> 0;
        };
    }
    /** How far a winged round lays itself into a turn, in degrees. */
    float lean(){
        return switch(this){
            case STORM -> 34;
            case SCALP -> 44;
            case KH59M -> 26;
            case KH69 -> 66;
            default -> 52;
        };
    }
    /** A data pack may set another range, zero keeps the built-in one. */
    int airRange(){
        if(ground())return 0;
        int own=MissileProfile.of(this).range();
        return own>0?own:role.range;
    }
    static boolean parked(boolean ground,double speed,float power,float gear,float fold,boolean folding){
        return ground && speed<.001 && power==0 && gear>=.999f && fold==0 && !folding;
    }

    // Relative loads for the game solver. One unit is a medium air-to-air store.
    double weight(){
        return switch(this){
            case R60 -> .32;
            case AIM9,AIM9X -> .49;
            case R73,MICA,MICA_EM -> .61;
            case AIM120C,AIM120D,R77,R771 -> .92;
            case METEOR,RAVEN -> 1.10;
            case R27,R27ET -> 1.35;
            case R27ER -> 1.62;
            case AGM65,KH25 -> 1.48;
            case KAB500 -> 2.45;
            case KH29,KH31 -> 2.8;
            case KH69 -> 3.15;
            case KH59M -> 3.7;
            case M9317 -> 3.4;
            case E57E6 -> .55;
            case M9338 -> .9;
            case STORM,SCALP -> 4.1;
        };
    }

    boolean ground(){return mode==Mode.XYZ;}
    boolean station(){return this==M9317||this==E57E6||this==M9338;}
    boolean cruise(){return ground()&&this!=KAB500;}
    boolean foldingCruise(){return this==STORM||this==SCALP||this==KH69;}
    // -6 is the reserved generic contact, never a weapon ordinal.
    int echo(){return ordinal()<5?-1-ordinal():-2-ordinal();}
    static Weapon fromEcho(int kind){return values()[kind < -6 ? -2-kind : -1-kind];}
    String shortName(){return this==AIM120C?"120C":this==AIM9?"A9":this==RAVEN?"RVN":this==SCALP?"EG":this==METEOR?"MET":this==MICA?"IR":this==STORM?"SS":id.toUpperCase(java.util.Locale.ROOT);}
    static final Weapon[] VIPER={AIM120C,AIM9};
    static final Weapon[] RAPTOR={AIM120C,AIM9,AIM9};
    static final Weapon[] RAFALE={SCALP,METEOR,MICA};

    enum Mode {
        IR, SARH, XYZ;
        boolean lost(boolean sameLock,boolean flares){
            return switch(this){
                case IR -> flares;
                case SARH -> !sameLock;
                case XYZ -> false;
            };
        }
    }
    final String id,label;
    final Mode mode;
    Weapon(String id,String label,Mode mode){
        role=mode==Mode.XYZ?null:AirRole.valueOf(name());
        this.id=id;this.label=label;this.mode=mode;}
    // Stable identifiers shared by the SBW map, labels and camera.
    int mapCode(){
        return switch(this){case R27->1;case R73->2;case STORM->3;case R77->5;case R60->6;case SCALP->7;case METEOR->8;case MICA->9;case AIM120C->10;case AIM9->11;case RAVEN->12;case KH59M->13;case KAB500->14;default->ordinal()+2;};
    }
    static final Weapon[] MIG={R27,R60},FENCER_RU={KH59M,R27,R60},FENCER={STORM,R27,R60},FLANKER={R27,R73,R77},FULLBACK={R27,R73,R77,KH69};
    static Weapon[] layout(int v){return v==FlightBlocks.F16C?VIPER:v==FlightBlocks.F22?RAPTOR:v==FlightBlocks.RAFALE?RAFALE:v<2?MIG:v==2?FENCER_RU:v==3?FENCER:v==6?FULLBACK:FLANKER;}
    String seekerName(){return role!=null&&role.handoff>0?"ARH":mode.name();}
    static void restoreFit(Weapon[] slots,int variant,int fit){
        for(int i=0;i<slots.length;i++)slots[i]=(fit&(1<<i))!=0?alternate(variant,i):layout(variant)[i];
    }
    static Weapon alternate(int variant,int slot){
        Weapon original=layout(variant)[slot];
        return switch(variant){
            case 0,1 -> slot==1?R73:original;
            case 2,3 -> slot==0?KH25:slot==1?KH29:original;
            case 4 -> slot==0?R27ET:slot==2?R771:original;
            case 5 -> slot==0?R27ER:original;
            case 6 -> slot==0?KH29:slot==2?KH31:original;
            case 7 -> slot==2?MICA_EM:original;
            case 8 -> slot==0?AGM65:AIM9X;
            case 9 -> slot==0?AIM120D:AIM9X;
            default -> original;
        };
    }
    static int shortcut(int variant,int key){
        Weapon[] slots=layout(variant);
        for(int i=0;i<slots.length;i++){
            if(key==82&&slots[i].mode==Mode.SARH||key==84&&slots[i].mode==Mode.IR)return i;
        }
        return -1;
    }
    static int shortcut(int variant,int key,int selected,int[] ammo){
        int first=shortcut(variant,key);
        if(variant!=FlightBlocks.F22||first<0||RAPTOR[first]!=AIM9)return first;
        // Keep a manually selected bay. Otherwise prefer the first loaded pair.
        if(selected==2&&ammo[2]>0)return 2;
        return ammo[first]==0&&ammo[2]>0?2:first;
    }
    static int restoredMask(int variant,int slot,int ammo,int[] saved){
        // Older saves only stored counts and consumed the highest station first.
        return (saved.length>=3||variant==FlightBlocks.F16C&&saved.length==2)&&slot<saved.length?saved[slot]:(1<<Math.clamp(ammo,0,capacity(variant,slot)))-1;
    }
    static int capacity(int v,int slot){return (v<2||v==FlightBlocks.F16C)&&slot==0?4:2;}
    // Even stations belong to the left wing, odd stations to the right.
    static boolean validStation(int variant,int slot,int station,long wings){
        return slot>=0&&slot<layout(variant).length&&station>=0&&station<capacity(variant,slot)
            &&(available(variant,slot,wings)&(1<<station))!=0;
    }
    static int available(int variant,int slot,long wings){
        int all=(1<<capacity(variant,slot))-1;
        if(variant==FlightBlocks.F22)return all;
        if((variant==FlightBlocks.RAFALE&&slot==2)||(variant==FlightBlocks.F16C&&slot==1)){
            if(WingDamage.broken(wings,0))all&=~1;
            if(WingDamage.broken(wings,1))all&=~2;
        }
        if(WingDamage.missing(wings,0))all&=0b1010;
        if(WingDamage.missing(wings,1))all&=0b0101;
        return all;
    }
    // The Fencer's swept panel translates the anchors while the rails stay parallel to the fuselage.
    static Vec3 sweepOffset(double x,double speed){
        double a=.49*FlightProfile.fencerSweep(speed);
        double dx=Math.max(0,Math.abs(x)-2.56); // the glove rail does not move
        return new Vec3(Math.signum(x)*dx*(Math.cos(a)-.46*Math.sin(a)-1),0,
            dx*(Math.sin(a)+.46*(Math.cos(a)-1)));
    }
    static Vec3 mount(int v,int slot,int n,double speed){
        double side=n%2==0?-1:1;
        if(v==FlightBlocks.F22)return new Vec3(RaptorBay.center(slot)+side*RaptorBay.spread(slot),2.035,-.15);
        Vec3[] stations=switch(v){
            case 0,1 -> WingStations.MIG_29;
            case 2,3 -> WingStations.SU_24M;
            case 4 -> WingStations.SU_30;
            case 5 -> WingStations.SU_33;
            case 6 -> WingStations.SU_34;
            case FlightBlocks.RAFALE -> WingStations.RAFALE_C;
            case FlightBlocks.F16C -> WingStations.F16C;
            default -> throw new IllegalArgumentException("Invalid aircraft "+v);
        };
        // MiG-29 and F-16 carry two pairs in slot zero.
        int pair=capacity(v,0)==4?(slot==0?n/2:2):slot;
        Vec3 point=stations[pair].multiply(side,1,1);
        return v==2||v==3?point.add(sweepOffset(point.x,speed)):point;
    }
    Vec3 storePosition(int variant,int slot,int station,double speed){
        Vec3 point=mount(variant,slot,station,speed);
        // Keep the upper contact surface against the same rail on mixed loadouts.
        double height=switch(this){
            case KH29 -> .183;
            case KH31 -> .187;
            case AGM65 -> .195;
            case R73 -> variant<2?.048:0;
            default -> 0;
        };
        return point.add(0,-height,0);
    }
}
