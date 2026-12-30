package flightblocks;

import java.util.Arrays;
import java.util.Locale;

final class PanelPixels {
    static final int SIZE=512, ROWS=320;
    final int[] pixels = new int[SIZE*ROWS];
    static final int MINT = 5570510;
    static final int ICE = 0xe6f8ff;
    static final int AMBER = 16758355;
    static final int GRID = 0x266171;
    static final int DARK = 0x020c13;
    boolean russian;
    // Five columns per glyph, low bit at the top. Shared Latin/Cyrillic shapes.
    static long glyph(char c) {
        return switch(c) {
            case '0' -> 0x3e5149453eL;
            case '1' -> 0x00427f4000L;
            case '2' -> 0x4261514946L;
            case '3' -> 0x2141454b31L;
            case '4' -> 0x1814127f10L;
            case '5' -> 0x2745454539L;
            case '6' -> 0x3c4a494930L;
            case '7' -> 0x0161110907L;
            case '8' -> 0x3649494936L;
            case '9' -> 0x064949291eL;
            case '-' -> 0x0808080808L;
            case '/' -> 0x4020100804L;
            case 'A','А' -> 0x7e1111117eL;
            case 'B','В' -> 0x7f49494936L;
            case 'C','С' -> 0x3e41414122L;
            case 'D' -> 0x7f4141221cL;
            case 'E','Е' -> 0x7f49494941L;
            case 'G' -> 0x3e4149497aL;
            case 'H','Н' -> 0x7f0808087fL;
            case 'I' -> 0x00417f4100L;
            case 'K','К' -> 0x7f08142241L;
            case 'L' -> 0x7f40404040L;
            case 'M','М' -> 0x7f020c027fL;
            case 'N' -> 0x7f0408107fL;
            case 'O','О' -> 0x3e4141413eL;
            case 'P','Р' -> 0x7f09090906L;
            case 'Q' -> 0x3e4151215eL;
            case 'R' -> 0x7f09192946L;
            case 'S' -> 0x2649494932L;
            case 'T','Т' -> 0x01017f0101L;
            case 'U' -> 0x3f4040403fL;
            case 'V' -> 0x1f2040201fL;
            case 'W' -> 0x7f2018207fL;
            case 'X','Х' -> 0x6314081463L;
            case 'Ф' -> 0x1c227f221cL;
            case 'Ж' -> 0x63147f1463L;
            case 'Y' -> 0x0304780403L;
            case 'Ь' -> 0x7f48484830L;
            case 'F' -> 0x7f09090901L;
            case 'Г' -> 0x7f01010101L;
            case 'Д' -> 0x703e21217fL;
            case 'З' -> 0x2241494936L;
            case 'И' -> 0x7f1008047fL;
            case 'Л' -> 0x403e01017fL;
            case 'П' -> 0x7f0101017fL;
            case 'У' -> 0x434448300fL;
            case 'Ч' -> 0x070808087fL;
            case 'Ш' -> 0x7f407f407fL;
            case 'Ы' -> 0x7f4830007fL;
            case 'Э' -> 0x224149493eL;
            case 'Я' -> 0x462919097fL;
            case 'Б' -> 0x7f49494931L;
            case 'Ю' -> 0x7f083e413eL;
            case 'Й' -> 0x7e1109047eL;
            case 'Ц' -> 0x3f2020bf60L;
            case 'Щ' -> 0x3f203fa07fL;
            case 'Ъ' -> 0x017f484830L;
            case 'Ё' -> 0x7f49494941L;
            case 'J' -> 0x2040413f01L;
            case 'Z' -> 0x6151494543L;
            case '.' -> 0x0060600000L;
            case ':' -> 0x0036360000L;
            default -> 0L;
        };
    }

    private void fill(int x,int y,int w,int h,int color) {
        for(int row=y;row<y+h;row++)
            Arrays.fill(pixels,row*SIZE+x,row*SIZE+x+w,color);
    }

    private void rect(int x,int y,int w,int h,int color) {
        fill(2*x,2*y,2*w,2*h,color);
    }

    private void text(int x,int y,String label,int scale,int color) {
        for(int i=0;i<label.length();i++) {
            long bits=glyph(label.charAt(i));
            for(int col=0;col<5;col++,bits>>>=8)
                for(int row=0;row<7;row++)
                    if((bits & (1L<<row))!=0)
                        if(scale==1) {
                            // Widen the left stem without filling counters or joining adjacent strokes.
                            fill(2*x+(col==4?0:5-col),2*y+row+row/3,
                                    col==4?2:1,row%3==2?2:1,color);
                        } else fill(2*x+(4-col)*scale,2*y+scale+row*scale,scale,scale,color);
            x+=4*scale;
        }
    }

    private void dot(int x,int y,int color) {
        rect(x,y,1,1,color);
    }

    private void bar(int x, int y, int color, double fraction) {
        for (int i = 0; i < 14; i++)
            rect(x + 4 * i, y, 3, 6, i < Math.round(fraction * 14) ? color : GRID);
    }

    void draw(double ticks, double heading, double pitch, double roll, int speed, int altitude, double verticalSpeed, double power, double energy, double gear, int range, boolean north) {
        int n4;
        Arrays.fill(this.pixels, DARK);
        int n5 = 0;
        while (n5 < 4) {
            this.rect(3 + 64 * n5, 1, 58, 1, GRID);
            ++n5;
        }
        double sweep = ticks * Math.PI / 34.0;
        int dy = -25;
        while (dy <= 25) {
            int dx = -25;
            while (dx <= 25) {
                double radius = Math.hypot(dx, dy);
                if (!(radius > 25.0)) {
                    int color;
                    double phase = (sweep - Math.atan2(dx, -dy) + Math.PI * 2) % (Math.PI * 2);
                    color = radius > 24.1 || Math.abs(radius - 12.0) < 0.5 || dx == 0 || dy == 0 ? GRID : 204836;
                    if (phase < 0.74) {
                        color += 4098 * (int)(8.0 - 10.0 * phase);
                    }
                    this.dot(31 + dx, 29 + dy, color);
                }
                ++dx;
            }
            ++dy;
        }
        double direction = Math.toRadians(north ? heading : 0.0);
        int n10 = 0;
        while (n10 < 5) {
            this.dot(31 + (int)Math.round((double)n10 * Math.sin(direction)), 29 - (int)Math.round((double)n10 * Math.cos(direction)), ICE);
            ++n10;
        }
        this.rect(30, 28, 3, 3, ICE);
        this.text(4, 57, north ? (russian ? "СЕВЕР" : "N UP") : (russian ? "КУРС" : "HDG"), 1, MINT);
        this.text(37, 57, range + (russian ? "М" : "M"), 1, ICE);
        this.text(68, 5, (russian ? "УЗ" : "KT"), 1, MINT);
        this.text(68, 13, "" + Math.clamp((long)speed, 0, 9999), 3, ICE);
        this.rect(68, 32, 55, 1, GRID);
        this.text(68, 37, (russian ? "ВЫСОТА М" : "ALT M"), 1, MINT);
        this.text(68, 45, "" + Math.clamp((long)altitude, -999, 99999), 2, ICE);
        this.text(132, 5, power>1 ? (russian?"ФОРСАЖ":"WEP") : (russian ? "ТЯГА" : "POWER"), 1, power>1?AMBER:MINT);
        this.text(132, 13, "" + Math.round(power * 100.0), 2, ICE);
        this.bar(132, 25, AMBER, Math.min(1.0, power/1.1));
        this.text(132, 36, (russian ? "ПЕРЕГР." : "LOAD G"), 1, MINT);
        this.text(132, 44, String.format(Locale.ROOT,"%.1f",energy), 2, ICE);
        this.bar(132, 56, Math.abs(energy)>6 ? AMBER : MINT, Math.min(1,Math.abs(energy)/9));
        this.text(196, 5, (russian ? "ШАССИ" : "GEAR"), 1, MINT);
        this.text(196, 14, gear < 0.05 ? (russian ? "ВНИЗ" : "DOWN") : (gear > 0.95 ? (russian ? "ВВЕРХ" : "UP") : (russian ? "ХОД" : "MOVE")), 2, gear < 0.05 ? MINT : AMBER);
        n10 = 0;
        while (n10 < 3) {
            this.rect(197 + n10 * 18, 27, 13, 4, gear < 0.05 ? MINT : (gear > 0.95 ? GRID : AMBER));
            ++n10;
        }
        this.text(196, 37, (russian ? "ВЕРТ СКОР" : "V SPEED"), 1, MINT);
        this.text(196, 46, "" + Math.clamp(Math.round(verticalSpeed), -999, 999), 2, ICE);
        double bank = Math.toRadians(roll);
        double sinBank=Math.sin(bank),cosBank=Math.cos(bank);
        int n11 = -36;
        while (n11 <= 37) {
            n4 = -118;
            while (n4 <= 119) {
                double horizon = n4*sinBank+n11*cosBank-pitch*1.3;
                pixels[(194+n11)*SIZE+128+n4] = Math.abs(horizon) < 1.3 ? ICE : (horizon < 0.0 ? 612214 : 5783344);
                ++n4;
            }
            ++n11;
        }
        this.text(135, 68, (russian ? "ПО ВЕРТИКАЛИ" : "VERTICAL"), 1, MINT);
        this.rect(134, 93, 49, 1, ICE);
        n11 = -3;
        while (n11 <= 3) {
            this.rect(157, 93 + 6 * n11, 6, 1, GRID);
            ++n11;
        }
        n11 = Math.clamp(Math.round(verticalSpeed), -17, 17);
        this.rect(145, 93 - Math.max(0, n11), 10, Math.abs(n11) + 1, n11 >= 0 ? MINT : AMBER);
        this.text(166, 91 - n11, "" + Math.clamp(Math.round(verticalSpeed), -99, 99), 1, ICE);
        n4 = -4;
        while (n4 <= 4) {
            this.rect(63 + n4 * 13, 66, 1, 4, GRID);
            ++n4;
        }
        this.text(48, 66, String.format(Locale.ROOT, "%03d", Math.floorMod(Math.round(heading), 360)), 2, MINT);
        this.rect(43, 96, 16, 2, AMBER);
        this.rect(70, 96, 16, 2, AMBER);
        this.rect(63, 96, 3, 3, AMBER);
        n4 = -2;
        while (n4 <= 2) {
            if (n4 != 0) {
                this.rect(59, 97 + 7 * n4, 11, 1, ICE);
            }
            ++n4;
        }
    }

    enum Layout {
        RAPTOR(0x88eaff), VIPER(0x99ff82), RAFALE(0x77ffd8), NAVY(0x8bf6e2), FULLBACK(0xb7dcff), MIG(0x61f5aa), FLANKER(0x68ddff), FENCER(0xffcc79);
        final int accent;
        Layout(int color){accent=color;}
    }

    private void radial(int cx,double angle,int from,int to,int color) {
        double x=Math.sin(angle), y=-Math.cos(angle);
        for(int i=from*2;i<=to*2;i++)
            fill(2*cx+(int)Math.round(x*i),60+(int)Math.round(y*i),2,2,color);
    }

    private double indicatedSpeed=Double.NaN,indicatedPower;
    void advance(int ticks,int speed,double power){
        double blend=ticks<0 || ticks>10 || Double.isNaN(indicatedSpeed) ? 1 : -Math.expm1(-ticks*.31);
        if(blend==1){indicatedSpeed=speed;indicatedPower=power;return;}
        indicatedSpeed+=(speed-indicatedSpeed)*blend;
        indicatedPower+=(power-indicatedPower)*blend;
    }
    static int dim(int rgb,int percent){
        if(percent==100)return rgb;
        return (((rgb>>16)&255)*percent/100<<16) | (((rgb>>8)&255)*percent/100<<8) | ((rgb&255)*percent/100);
    }

    private void gauge(int cx,String unit,int value,double fraction,int accent) {
        rect(cx-32,0,64,64,DARK);
        for(int i=0;i<=240;i++){
            double angle=Math.toRadians(i-120);
            radial(cx,angle,26,27,i>210?AMBER:GRID);
            if(i%10==0)radial(cx,angle,i%30==0?21:24,26,i>210?AMBER:accent);
        }
        double angle=Math.toRadians(240*Math.clamp(fraction,0.,1.)-120);
        radial(cx,angle,-3,20,ICE);
        rect(cx-2,28,5,5,accent);
        String digits=Integer.toString(Math.clamp(value,-999,99999));
        rect(cx-21,37,42,14,DARK);
        text(cx-4*digits.length(),39,digits,2,ICE);
        text(cx-2*unit.length(),55,unit,1,accent);
    }

    private final int[] standard=new int[128*SIZE];
    void remember(){System.arraycopy(pixels,0,standard,0,standard.length);}
    void pages(Jet jet,int[] pages){
        var s=jet.systems;
        for(int i=0;i<4;i++){
            int page=pages[i],x=64*i;
            if((s.health(3)<30&&i==3)||(s.health(3)==0&&i==0)){
                rect(x,0,64,64,0x040608);continue;
            }
            if(page==0)continue;
            if(page<=4){
                for(int y=0;y<128;y++)System.arraycopy(standard,y*SIZE+128*(page-1),pixels,y*SIZE+2*x,128);
                continue;
            }
            rect(x,0,64,64,DARK);
            if(page==5){
                for(int k=0;k<4;k++){
                    text(x+3,3+15*k,new String[]{"L","R","TAIL","BUS"}[k]+" "+s.health(k),1,ICE);
                    bar(x+3,10+15*k,s.health(k)<30?AMBER:MINT,s.health(k)/100.);
                }
            }else if(page==6){
                var wp=s.waypoint!=null?s.waypoint:s.target;
                text(x+4,4,"NAV",1,MINT);
                if(wp!=null){
                    double dx=wp.getX()-jet.getX(),dz=wp.getZ()-jet.getZ();
                    text(x+4,15,""+Math.floorMod(Math.round(Math.toDegrees(Math.atan2(dx,-dz))),360),2,ICE);
                    text(x+4,35,"DIST M",1,MINT);
                    text(x+4,45,""+Math.min(99999,Math.round(Math.hypot(dx,dz))),2,ICE);
                }
            }else if(page==7){
                text(x+4,4,"LOAD",1,MINT);
                for(int k=0;k<s.slots.length;k++)
                    text(x+4,15+k*14,s.slots[k].shortName()+" "+s.ammo[k],2,!s.gunMode&&s.selected==k?AMBER:ICE);
            }else{
                for(int y=0;y<104;y++)System.arraycopy(pixels,(128+y)*SIZE+64,pixels,(y+12)*SIZE+2*x,128);
            }
        }
    }

    void rafale(Avionics systems,boolean night){
        boolean danger=systems.incoming>0||systems.tracked>0;
        int accent=danger?AMBER:MINT;
        rect(192,0,64,64,DARK);
        text(195,3,"SPECTRA",1,accent);
        text(195,15,systems.incoming>0?"MISSILE":systems.tracked>0?"LOCK":"CLEAR",1,accent);
        text(195,35,"M88",1,MINT);
        for(int i=0;i<2;i++){
            int health=systems.engines.health(i);
            bar(195,46+i*10,health<40?AMBER:MINT,health/100.);
        }
        if(night)for(int y=0;y<128;y++)for(int x=0;x<512;x++){
            int i=y*SIZE+x;
            pixels[i]=nightColor(pixels[i]);
        }
    }

    private void swap(int a,int b){
        for(int y=0;y<128;y++)for(int x=0;x<128;x++){
            int i=y*SIZE+x+a*128,j=y*SIZE+x+b*128;
            int c=pixels[i];pixels[i]=pixels[j];pixels[j]=c;
        }
    }
    void custom(int variant,Avionics s,int speed,int altitude,float power,boolean alternate){
        if(!alternate){
            if(variant==1)gauge(96,"KT",speed,indicatedSpeed/250.,MINT);
            if(variant==3||variant==6){
                rect(128,0,64,64,DARK);
                text(132,5,"FUEL",1,MINT);
                text(132,14,""+Math.round(s.fuel),2,ICE);
                bar(132,27,MINT,s.fuel/100);
                text(132,36,"THR",1,MINT);
                text(132,44,""+Math.round(power*100),2,ICE);
                bar(132,57,AMBER,power/1.1);
            }
            if(variant==5)gauge(160,"WEP",Math.round(power*100),indicatedPower/1.1,MINT);
            if(variant==4)swap(0,1);
            if(variant==6){swap(0,1);swap(2,3);}
            if(variant==3)swap(1,2);
        }
    }

    // A separate atlas strip keeps the standby needles independent of MFD page swaps.
    void standby(int speed,int altitude,double power,double fuel,double g,boolean night){
        dial(0,"KT",speed/850.,night);
        dial(1,"RPM",power/1.1,night);
        dial(2,"ALT",altitude/12000.,night);
        dial(3,"FUEL",fuel/100.,night);
        dial(4,"G",(g+3)/12.,night);
    }
    // Last three 64px cells of the standby strip. The main four MFD pages
    // are independent of these needles, including when a page is reassigned.
    void flightDials(double heading,double climb,double gear,boolean night){
        dial(5,"V/S",Math.clamp(.5+climb/100,0.,1.),night);
        dial(6,"GEAR",gear,night);
        int x=480;
        fill(448,256,64,64,0x101a22);
        int ink=night?MINT:ICE;
        for(int i=0;i<36;i++){
            double angle=Math.toRadians(i*10-heading);
            for(int r=i%3==0?20:25;r<=28;r++)
                fill(x+(int)(r*Math.sin(angle)),288-(int)(r*Math.cos(angle)),2,2,ink);
        }
        int degrees=Math.floorMod(Math.round(heading),360);
        String digits=Integer.toString(degrees);
        text(240-2*digits.length(),141,digits,1,ink);
        fill(479,261,3,8,AMBER);
    }

    private void dial(int column,String label,double fraction,boolean night){
        int x=32+column*64;
        int ink=night?MINT:ICE;
        fill(x-32,256,64,64,0x101a22);
        for(int i=0;i<=30;i++){
            double a=Math.toRadians(i*9-135);
            for(int r=i%5==0?19:24;r<28;r++)
                fill(x+(int)(r*Math.sin(a)),288-(int)(r*Math.cos(a)),2,2,i>26?AMBER:ink);
        }
        text(x/2-2*label.length(),149,label,1,ink);
        double a=Math.toRadians(270*Math.clamp(fraction,0.,1.)-135);
        for(int r=-5;r<=22;r++)
            fill(x+(int)(r*Math.sin(a)),288-(int)(r*Math.cos(a)),2,2,0xff7840);
        fill(x-2,286,5,5,0xaec4ce);
    }

    // The F-22 keeps pages 0..3 selectable. The small flight data screen
    // uses its own atlas cell, so changing a page cannot erase the airspeed.
    private void raptorDial(int x, String label, int value, double fraction) {
        rect(x-32,0,64,64,0x040d24);
        for(int i=0;i<180;i++){
            double a=Math.toRadians(2*i);
            int dx=(int)Math.round(25*Math.sin(a)),dy=(int)Math.round(25*Math.cos(a));
            dot(x+dx,31-dy,0x3763a3);
            dot(x+dx/2,31-dy/2,0x193b6a);
            if(i%15==0)dot(x+dx*9/10,31-dy*9/10,ICE);
        }
        double a=Math.toRadians(300*Math.clamp(fraction,0.,1.)-150);
        int px=x+(int)(25*Math.sin(a)),py=31-(int)(25*Math.cos(a));
        rect(px-1,py-1,3,3,MINT);
        String digits=Integer.toString(value);
        rect(x-17,24,34,14,0x040d24);
        text(x-4*digits.length(),26,digits,2,ICE);
        text(x-2*label.length(),42,label,1,MINT);
    }

    void instruments(Layout layout,int speed,int altitude,double power,double energy,boolean analog,boolean night){
        int accent=layout.accent;
        if(layout==Layout.FENCER){
            for(int y=0;y<128;y++)for(int x=384;x<512;x++){
                int i=y*SIZE+x;
                pixels[i]=pixels[i]==DARK?0x7d3904:0xffcd48;
            }
        }
        if(analog){
            gauge(96,russian?"УЗ":"KT",speed,(Double.isNaN(indicatedSpeed)?speed:indicatedSpeed)/250.,accent);
            gauge(160,power>1?(russian?"ФОРСАЖ":"WEP"):(russian?"ТЯГА":"POWER"),
                    (int)Math.round(power*100),(Double.isNaN(indicatedSpeed)?power:indicatedPower)/1.1,power>1?AMBER:accent);
            rect(194,34,61,29,DARK);
            text(196,36,russian?"ВЫСОТА М":"ALT M",1,accent);
            text(196,45,Integer.toString(Math.clamp(altitude,-999,99999)),2,ICE);
            bar(196,57,energy<.18?AMBER:accent,energy);
        }
        if(layout==Layout.RAPTOR){
            // Preserve a separate speed/altitude readout in both MFD modes.
            rect(192,64,64,64,DARK);
            text(196,68,russian?"УЗ":"KT",1,MINT);
            text(196,77,Integer.toString(Math.clamp(speed,0,9999)),2,ICE);
            text(196,97,russian?"ВЫСОТА М":"ALT M",1,MINT);
            text(196,106,Integer.toString(Math.clamp(altitude,-999,99999)),2,ICE);
            if(!analog){
                raptorDial(96,russian?"ТЯГА":"THR",(int)Math.round(power*100),power/1.1);
                raptorDial(160,russian?"ТОПЛ":"FUEL",(int)Math.round(energy*100),energy);
            }
        }
        for(int i=0;i<pixels.length;i++){
            int c=pixels[i]==MINT?accent:pixels[i];
            pixels[i]=night?nightColor(c):c;
        }
    }

    private static int nightColor(int c){
        return ((c>>16)*3/4<<16)|(((c>>8)&255)*3/5<<8)|((c&255)*2/5);
    }

        void contact(double dx, double dz, double yaw, int range) {
        contact(dx,dz,yaw,range,0);
    }
    void contact(double dx,double dz,double yaw,int range,int kind){
        if (Math.hypot(dx, dz) > (double)range) {
            return;
        }
        double angle = Math.toRadians(yaw);
        int x = 31 + (int)Math.round((-dx * Math.cos(angle) - dz * Math.sin(angle)) * 23.0 / (double)range);
        int y = 29 + (int)Math.round((dx * Math.sin(angle) - dz * Math.cos(angle)) * 23.0 / (double)range);
        this.rect(x - 1, y - 1, 3, 3, kind==0?MINT:kind>0?0xff5948:0xffcb65);
    }
}
