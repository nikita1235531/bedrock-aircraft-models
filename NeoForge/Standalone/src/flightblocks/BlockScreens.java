package flightblocks;

import java.util.Arrays;

/**
 * Cockpit screens made of large square pixels. One strip holds five of them:
 * the wide one (12 by 5), left, horizon, right and the small one on the pedestal (5 by 5 each).
 */
final class BlockScreens {
    static final int WIDTH=32,HEIGHT=5,BLOCK=8,TOP=448;
    private static final int OFF=0x0e0f10,SKY=0x2cb2aa,SKY_DARK=0x24a099,GROUND=0x261f03,WING=0xbcbcbc;
    final int[] cells=new int[WIDTH*HEIGHT];

    private void put(int x,int y,int colour){if(x>=0&&x<WIDTH&&y>=0&&y<HEIGHT)cells[y*WIDTH+x]=colour;}
    private void bar(int x,int y,int length,double share,int colour){
        int lit=(int)Math.round(Math.clamp(share,0.,1.)*length);
        for(int i=0;i<length;i++)put(x+i,y,i<lit?((i&1)==0?colour:shade(colour,82)):OFF);
    }
    private void column(int x,double share,int colour){
        int lit=(int)Math.round(Math.clamp(share,0.,1.)*HEIGHT);
        for(int i=0;i<lit;i++)put(x,HEIGHT-1-i,colour);
    }
    static int shade(int c,int percent){return ((c>>16&255)*percent/100)<<16|((c>>8&255)*percent/100)<<8|(c&255)*percent/100;}
    static int accent(int variant){
        return switch(variant){
            case 0,1 -> 0x58dc6c; case 2,3 -> 0xe0a040; case 4 -> 0x58dc6c; case 5 -> 0x56b4de; case 6 -> 0x3ad2b4;
            case 7 -> 0x64e6c0; case 8 -> 0x8ce05c; default -> 0x6cc0f0;
        };
    }
    /** Is the middle of this cell above the horizon? Cell offsets from the centre, y down. */
    static boolean sky(double x,double y,double pitch,double roll){
        double a=Math.toRadians(roll);
        return x*Math.sin(a)+y*Math.cos(a)-pitch/14<.35;
    }

    void draw(Jet jet,int range,boolean north,boolean night){
        var s=jet.systems;
        int colour=accent(jet.variant),dim=shade(colour,45);
        Arrays.fill(cells,OFF);
        // Wide screen: the sky around the aircraft on the left, engine and fuel on the right.
        put(2,1,dim);put(1,2,dim);put(2,2,colour);put(3,2,dim);put(2,3,dim);
        for(var e:s.contacts){
            double dx=e.x()-jet.getX(),dz=e.z()-jet.getZ();
            if(Math.hypot(dx,dz)>range)continue;
            double a=Math.toRadians(north?180:jet.getYRot());
            int x=2+(int)Math.round((-dx*Math.cos(a)-dz*Math.sin(a))*2/range),y=2+(int)Math.round((dx*Math.sin(a)-dz*Math.cos(a))*2/range);
            if(x!=2||y!=2)put(x,y,e.id()==s.locked?0xffcb40:e.own()?0xd8f0ff:0xf04030);
        }
        int power=jet.power>1?0xf08a30:colour;
        bar(6,1,5,jet.power/1.1,power);bar(6,2,5,jet.power/1.1,shade(power,80));
        bar(6,4,5,s.fuel/100,s.fuel<20?0xf04030:shade(colour,70));
        // Left: speed, height and load as columns.
        for(int x=12;x<17;x+=2)for(int y=0;y<4;y+=2)put(x,y,0x2a2d30);
        column(12,jet.speed()/500,WING);column(14,jet.getY()/400,colour);column(16,Math.abs(jet.load)/9,Math.abs(jet.load)>6?0xf04030:WING);
        // Middle: horizon with the wings of the aircraft.
        for(int y=0;y<5;y++)for(int x=0;x<5;x++)put(17+x,y,sky(x-2,y-2,jet.getXRot()*-1,jet.roll)?((x+y&1)==0?SKY:SKY_DARK):GROUND);
        for(int x:new int[]{0,1,3,4})put(17+x,2,WING);
        // Right: one row for every kind of store, a red frame when something is on its way.
        for(int i=0;i<Math.min(5,s.slots.length);i++)
            for(int k=0;k<Math.min(4,Weapon.capacity(jet.variant,i));k++){
                // Empty stations stay visible as dark cells.
                boolean loaded=k<s.ammo[i],chosen=!s.gunMode&&s.selected==i;
                put(23+k,i,loaded?chosen?0xffcb40:shade(WING,(i&1)==0?100:62):chosen?0x5a4a20:0x34373a);
            }
        if(s.incoming>0||s.hot())for(int y=0;y<5;y++)put(22,y,0xf04030);
        // Pedestal: three wheels and the flaps.
        int gear=jet.gear>.95f?colour:jet.gear<.05f?0x303336:0xf0a030;
        put(29,1,gear);put(28,3,gear);put(30,3,gear);
        if(s.flaps>.1f){put(27,4,dim);put(31,4,dim);}
        if(night)for(int i=0;i<cells.length;i++)cells[i]=shade(cells[i],55);
    }
}
