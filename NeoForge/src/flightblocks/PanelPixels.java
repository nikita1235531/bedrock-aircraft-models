package flightblocks;

import java.util.Arrays;
import java.util.Locale;

final class PanelPixels {
    final int[] pixels = new int[65536];
    static final int MINT = 5570510;
    static final int ICE = 11267839;
    static final int AMBER = 16758355;
    static final int GRID = 1593434;
    static final int DARK = 267550;
    boolean russian;
    private static final String ABC = "0123456789-ABCDEFGHIJKLMNOPQRSTUVWXYZАВГДЕЖЗИКЛМНОПРСТУХЧШЫЬЭЯ/Б";
    private static final int[] FONT = new int[]{31599, 11415, 29671, 29647, 23497, 31183, 31215, 29257, 31727, 31695, 448, 11242, 27566, 31015, 27502, 31207, 31204, 31087, 23533, 29847, 4686, 23469, 18727, 24557, 24429, 31599, 31716, 31611, 27565, 31183, 29842, 23407, 23402, 23549, 23213, 23186, 29351,
        11245, 27566, 31012, 11119, 31207, 23533, 25486, 23549, 23469, 15213, 24557, 23533, 31599, 31597, 27556, 31015, 29842, 23502, 23213, 23497, 23407, 18799, 18862, 29391, 15085, 4772, 31150};

    private void rect(int x, int y, int width, int height, int color) {
        for (int row = y; row < y + height; row++)
            Arrays.fill(pixels, row * 256 + x, row * 256 + x + width, color);
    }

    private void text(int x, int y, String label, int scale, int color) {
        for (char c : label.toCharArray()) {
            int glyph = ABC.indexOf(c);
            if (glyph >= 0) for (int bit = 0; bit < 15; bit++) {
                if ((FONT[glyph] & (1 << (14 - bit))) != 0)
                    rect(x + scale * (bit % 3), y + scale * (bit / 3), scale, scale, color);
            }
            x += 4 * scale;
        }
    }

    private void dot(int x, int y, int color) {
        pixels[y * 256 + x] = color;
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
        this.text(38, 57, range + (russian ? "М" : "M"), 1, ICE);
        this.text(68, 5, (russian ? "КМ/Ч" : "KMH"), 1, MINT);
        this.text(68, 13, "" + Math.clamp((long)speed, 0, 9999), 3, ICE);
        this.rect(68, 32, 55, 1, GRID);
        this.text(68, 37, (russian ? "ВЫСОТА М" : "ALT M"), 1, MINT);
        this.text(68, 45, "" + Math.clamp((long)altitude, -999, 99999), 2, ICE);
        this.text(132, 5, (russian ? "ТЯГА" : "POWER"), 1, MINT);
        this.text(132, 13, "" + Math.round(power * 100.0), 2, ICE);
        this.bar(132, 25, AMBER, Math.min(1.0, power));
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
        int n11 = -18;
        while (n11 <= 18) {
            n4 = -59;
            while (n4 <= 59) {
                double horizon = (double)n4 * Math.sin(bank) + (double)n11 * Math.cos(bank) - pitch * 0.65;
                this.dot(64 + n4, 97 + n11, Math.abs(horizon) < 0.65 ? ICE : (horizon < 0.0 ? 612214 : 5783344));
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
        this.text(166, 89 - n11, "" + Math.clamp(Math.round(verticalSpeed), -99, 99), 1, ICE);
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
        for(int i=from*2;i<=to*2;i++)dot(cx+(int)Math.round(x*i*.5),30+(int)Math.round(y*i*.5),color);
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
            gauge(96,russian?"КМ/Ч":"KMH",speed,speed/450.,accent);
            gauge(160,russian?"ТЯГА":"POWER",(int)Math.round(power*100),power/1.5,accent);
            rect(194,34,61,29,DARK);
            text(196,36,russian?"ВЫСОТА М":"ALT M",1,accent);
            text(196,45,Integer.toString(Math.clamp(altitude,-999,99999)),2,ICE);
            bar(196,57,energy<.18?AMBER:accent,energy);
        }
        for(int i=0;i<116*256;i++){
            int c=pixels[i]==MINT?accent:pixels[i];
            if(night) c=((c>>16)*3/4<<16)|(((c>>8)&255)*3/5<<8)|((c&255)*2/5);
            pixels[i]=c;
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
