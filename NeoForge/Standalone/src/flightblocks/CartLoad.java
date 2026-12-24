package flightblocks;

// Low byte is the last store loaded. Weapon ordinals are stable across saves.
final class CartLoad {
    private static final Weapon[] TYPES=Weapon.values();
    static int size(int load){return (39-Integer.numberOfLeadingZeros(load))/8;}
    static int push(int load,Weapon w){return size(load)==4?load:(load<<8)|(w.ordinal()+1);}
    static Weapon at(int load,int i){
        int id=(load>>>(8*i))&255;
        return id==0||id>TYPES.length?null:TYPES[id-1];
    }
}
