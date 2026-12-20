package flightblocks;

import net.minecraft.world.phys.Vec3;

enum Weapon {
    // Keep ordinals stable for entity registrations, saves and map packets.
    R27("r27","Р-27",Mode.SARH),R60("r60","Р-60",Mode.IR),R73("r73","Р-73",Mode.IR),
    R77("r77","Р-77",Mode.SARH),STORM("storm_shadow","Storm Shadow",Mode.XYZ);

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
    Weapon(String id,String label,Mode mode){this.id=id;this.label=label;this.mode=mode;}
    // Stable identifiers shared by the SBW map, labels and camera.
    int mapCode(){
        return switch(this){case R27->1;case R73->2;case STORM->3;case R77->5;case R60->6;};
    }
    static final Weapon[] MIG={R27,R60},FENCER={STORM,R27,R60},FLANKER={R27,R73,R77};
    static Weapon[] layout(int v){return v<2?MIG:v<4?FENCER:FLANKER;}
    static int shortcut(int variant,int key){
        Weapon[] slots=layout(variant);
        for(int i=0;i<slots.length;i++){
            if(key==82&&slots[i]==R27||key==84&&slots[i].mode==Mode.IR)return i;
        }
        return -1;
    }
    static int capacity(int v,int slot){return v<2&&slot==0?4:2;}
    // Even stations belong to the left wing, odd stations to the right.
    static int available(int variant,int slot,long wings){
        int all=(1<<capacity(variant,slot))-1;
        if(WingDamage.missing(wings,0))all&=0b1010;
        if(WingDamage.missing(wings,1))all&=0b0101;
        return all;
    }
    static Vec3 mount(int v,int slot,int n,double speed){
        double side=n%2==0?-1:1;
        if(v<2){
            double x=slot==1?3.49:n>=2?2.23:2.86;
            return new Vec3(x*side,slot==1?1.91:1.86,1.18+(x-2.86)*.7);
        }
        if(v<4){
            double x=slot==0?3.31:slot==1?5.93:4.62;
            double a=.49*Math.clamp((speed-230)/190.,0.,1.);
            double z=2.98+(x-3.31)*.393;
            return new Vec3(side*(x+(x-2.56)*(Math.cos(a)-.46*Math.sin(a)-1)),
                slot==0?1.89:2.17,z+(x-2.56)*(Math.sin(a)+.46*(Math.cos(a)-1)));
        }
        return new Vec3(side*(slot==0?3.3:slot==1?5.34:4.31),slot==0?2.09:slot==1?2.18:2.12,
            slot==0?1.63:slot==1?2.45:2);
    }
}