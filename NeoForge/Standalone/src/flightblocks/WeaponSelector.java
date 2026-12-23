package flightblocks;

/** Cycle weapon types in loadout order. A type may span several physical bays. */
final class WeaponSelector {
    static int loaded(Weapon[] slots,int[] ammo,Weapon type){
        for(int i=0;i<slots.length;i++)if(slots[i]==type&&ammo[i]>0)return i;
        return -1;
    }
    static int next(Weapon[] slots,int[] ammo,int current){
        int first=-1;
        boolean passed=current<0;
        for(int i=0;i<slots.length;i++){
            boolean duplicate=false;
            for(int j=0;j<i;j++)if(slots[i]==slots[j]){duplicate=true;break;}
            if(duplicate)continue;
            if(current>=0&&slots[i]==slots[current]){passed=true;continue;}
            int slot=loaded(slots,ammo,slots[i]);
            if(slot<0)continue;
            if(passed)return slot;
            if(first<0)first=slot;
        }
        if(first>=0||current<0)return first;
        return ammo[current]>0?current:loaded(slots,ammo,slots[current]);
    }
    static int total(Weapon[] slots,int[] ammo,int slot){
        int count=0;
        for(int i=0;i<slots.length;i++)if(slots[i]==slots[slot])count+=ammo[i];
        return count;
    }
}
