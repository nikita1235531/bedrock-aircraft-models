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
    KH25("kh25","Х-25",Mode.XYZ), KH69("kh69","Х-69",Mode.XYZ);

    net.minecraft.resources.ResourceLocation itemId(){
        return FlightBlocks.id(id);
    }
    private final AirRole role;
    AirRole role(){return role;}
    int airRange(){return ground()?0:role.range;}
    static boolean parked(boolean ground,double speed,float power,float gear,float fold,boolean folding){
        return ground && speed<.001 && power==0 && gear>=.999f && fold==0 && !folding;
    }

    boolean ground(){return mode==Mode.XYZ;}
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
    static Vec3 mount(int v,int slot,int n,double speed){
        double side=n%2==0?-1:1;
        if(v==FlightBlocks.F16C){
            if(slot==1)return new Vec3(side*5.02,1.825,1.69);
            return n<2?new Vec3(side*2.18,1.42,.78):new Vec3(side*3.23,1.42,1.29);
        }
        if(v==6&&slot==3)return new Vec3(side*2.35,2.05,.88);
        if(v==FlightBlocks.F22)return new Vec3(RaptorBay.center(slot)+side*.22,2.035,-.15);
        if(v==FlightBlocks.RAFALE)return new Vec3(side*(slot==0?2.16:slot==1?3.5:5.562),
            slot==0?1.54:slot==1?1.82:2.41,slot==0?.92:slot==1?1.76:2.95);
        if(v<2){
            double x=slot==1?3.49:n>=2?2.23:2.86;
            return new Vec3(x*side,slot==1?1.59:n>=2?1.57:1.53,1.18+(x-2.86)*.7);
        }
        if(v<4){
            double x=slot==0?3.31:slot==1?5.93:4.62;
            double a=.49*Math.clamp((speed-230)/190.,0.,1.);
            double z=2.98+(x-3.31)*.393;
            return new Vec3(side*(x+(x-2.56)*(Math.cos(a)-.46*Math.sin(a)-1)),
                slot==0?1.89:2.17,z+(x-2.56)*(Math.sin(a)+.46*(Math.cos(a)-1)));
        }
        return new Vec3(side*(slot==0?3.3:slot==1?5.34:4.31),slot==0?2.09:slot==1?2.18:2.12,
            (v==6?.55:0)+(slot==0?1.63:slot==1?3.06:2.28));
    }
}