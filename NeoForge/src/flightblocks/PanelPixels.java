package flightblocks;

import java.util.Arrays;
import java.util.Locale;

final class PanelPixels {
    static final int SIZE=512, ROWS=232;
    final int[] pixels = new int[SIZE*ROWS];
    static final int MINT = 5570510;
    static final int ICE = 0xe6f8ff;
    static final int AMBER = 16758355;
    static final int GRID = 0x266171;
    static final int DARK = 0x020c13;
    boolean russian;
    // Five columns per glyph, low bit at the top. Shared Latin/Cyrillic shapes.
    private static long glyph(char c) {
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
        this.bar(132, 25, AMBER, Math.min(1.0, power/Throttle.MAX));
        this.text(132, 36, (russian ? "ЭНЕРГИЯ" : "ENERGY"), 1, MINT);
        this.text(132, 44, (String)(energy < 0.0 ? "--" : "" + Math.round(energy * 100.0)), 2, ICE);
        this.bar(132, 56, energy < 0.18 ? AMBER : MINT, energy);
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
        MIG(0x61f5aa), FLANKER(0x68ddff), FENCER(0xffcc79);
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

    void instruments(Layout layout,int speed,int altitude,double power,double energy,boolean analog,boolean night){
        int accent=layout.accent;
        if(analog){
            gauge(96,russian?"УЗ":"KT",speed,(Double.isNaN(indicatedSpeed)?speed:indicatedSpeed)/250.,accent);
            gauge(160,power>1?(russian?"ФОРСАЖ":"WEP"):(russian?"ТЯГА":"POWER"),
                    (int)Math.round(power*100),(Double.isNaN(indicatedSpeed)?power:indicatedPower)/Throttle.MAX,power>1?AMBER:accent);
            rect(194,34,61,29,DARK);
            text(196,36,russian?"ВЫСОТА М":"ALT M",1,accent);
            text(196,45,Integer.toString(Math.clamp(altitude,-999,99999)),2,ICE);
            bar(196,57,energy<.18?AMBER:accent,energy);
        }
        for(int i=0;i<pixels.length;i++){
            int c=pixels[i]==MINT?accent:pixels[i];
            pixels[i]=night?nightColor(c):c;
        }
    }

    private static int nightColor(int c){
        return ((c>>16)*3/4<<16)|(((c>>8)&255)*3/5<<8)|((c&255)*2/5);
    }

    // Keep an unmodified source row so two displays may show the same page.
    private final int[] source=new int[SIZE*128];
    void station(Stations seat,Stations.Data data,boolean night){
        System.arraycopy(pixels,0,source,0,source.length);
        int color=switch(seat){
            case MIG -> Layout.MIG.accent;
            case FLANKER -> Layout.FLANKER.accent;
            case PILOT -> Layout.FENCER.accent;
            case NAV -> 0x7ef1e3;
        };
        for(int i=0;i<4;i++){
            int page=seat.page(i), x=i*64;
            if(page<4){
                for(int row=0;row<128;row++)
                    System.arraycopy(source,row*SIZE+128*page,pixels,row*SIZE+2*x,128);
                continue;
            }
            rect(x,0,64,64,DARK);
            rect(x+3,1,58,1,color);
            switch(page){
                case 4 -> {
                    String[] labels=russian?new String[]{"ЛЕВ","ПРАВ","ХВОСТ","СЕТЬ"}:new String[]{"L","R","TAIL","BUS"};
                    for(int j=0;j<4;j++){
                        int hp=AirframeHealth.health(data.damage(),j), y=5+11*j;
                        int tint=hp<30?0xff5948:hp<75?AMBER:color;
                        text(x+4,y,labels[j],1,ICE);
                        rect(x+25,y,20,4,GRID);
                        rect(x+25,y,(hp+4)/5,4,tint);
                        text(x+48,y,""+hp,1,tint);
                    }
                    text(x+4,53,russian?"ДВ":"ENG",1,ICE);
                    text(x+32,53,russian?"ШАС":"GEAR",1,ICE);
                    for(int j=0;j<4;j++)
                        rect(x+17+7*(j%2)+32*(j/2),53,5,5,(data.faults()&(1<<j))==0?color:0xff5948);
                }
                case 5 -> {
                    text(x+4,5,russian?"КУРС":"HDG",1,color);
                    text(x+32,4,""+data.heading(),2,ICE);
                    rect(x+4,16,56,1,GRID);
                    if(data.distance()<0){
                        text(x+4,27,russian?"НЕТ МЕТКИ":"NO PIN",1,AMBER);
                    }else{
                        double turn=Math.toRadians(data.course()-data.heading());
                        for(int k=-5;k<=15;k++){
                            int half=k<8?0:(15-k)/2;
                            for(int l=-half;l<=half;l++){
                                int u=(int)Math.round(k*Math.sin(turn)+l*Math.cos(turn));
                                int v=(int)Math.round(-k*Math.cos(turn)+l*Math.sin(turn));
                                dot(x+20+u,34+v,color);
                            }
                        }
                        text(x+37,29,""+data.course(),2,ICE);
                        text(x+5,54,data.distance()+(russian?" М":" M"),1,color);
                    }
                }
                case 6 -> {
                    String first=seat==Stations.MIG || seat==Stations.FLANKER?"R-27":"STORM";
                    for(int j=0;j<3;j++){
                        int y=4+19*j, count=j==0?data.first():j==1?data.second():data.third();
                        if(count<0)continue;
                        int tint=j==data.active()?color:ICE;
                        text(x+4,y,j==0?first:j==2?(seat==Stations.FLANKER?"R-77":"R-60"):seat==Stations.MIG?"R-60":seat==Stations.FLANKER?"R-73":"R-27",2,tint);
                        text(x+49,y,""+Math.min(count,9),2,count==0?AMBER:tint);
                        for(int k=0;k<(seat==Stations.MIG && j==0?4:2);k++)
                            rect(x+5+13*k,y+15,11,2,k<count?tint:GRID);
                    }
                }
                case 7 -> {
                    for(int row=0;row<104;row++)
                        System.arraycopy(pixels,(128+row)*SIZE+64,pixels,(12+row)*SIZE+x*2,128);
                    rect(x+4,60,56,1,color);
                }
            }
        }
        // Recessed pixel rims outside the instrument readouts.
        for(int x=0;x<256;x+=64){
            rect(x,0,64,1,0x597781);
            rect(x,1,1,62,0x405a64);
            rect(x,63,64,1,0x101c25);
            rect(x+63,1,1,62,0x192c36);
            for(int u:new int[]{x+1,x+61}) for(int v:new int[]{1,61}){
                rect(u,v,2,2,0x314955);
                dot(u,v,0x98b1b5);
            }
        }
        // A failed electrical bus blanks the outer MFDs, leaving backup instruments.
        int bus=AirframeHealth.health(data.damage(),AirframeHealth.BUS);
        if(bus<30)rect(192,0,64,64,DARK);
        if(bus==0)rect(0,0,64,64,DARK);
        if(night)for(int i=0;i<pixels.length;i++){
            pixels[i]=nightColor(pixels[i]);
        }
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
