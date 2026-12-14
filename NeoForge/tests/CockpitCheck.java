package flightblocks;

import java.util.Arrays;

public final class CockpitCheck {
    public static void main(String[] args) {
        var screen = new PanelPixels();
        var look = new LookMotion();
        for (int i = 0; i < 360; i++) {
            int range = 64 << (i % 3);
            boolean north = i % 2 == 0;
            screen.draw(i, i, i%180-90, i-180, i*7, i*14-60, i-180,
                i/240., i/360., i/359., range, north);
            int hash = Arrays.hashCode(screen.pixels);
            screen.contact(range+1, 0, i, range);
            assert hash == Arrays.hashCode(screen.pixels);
            screen.contact(0, 0, i, range);
            assert screen.pixels[58*PanelPixels.SIZE+62] == PanelPixels.MINT;
            look.update(i*16000000L, i/120, i%70<50, i*3, -i*2);
            assert Math.abs(look.yaw) <= 180 && Math.abs(look.pitch) <= 82;
            if (i%120 == 0) assert look.yaw == 0 && look.pitch == 0;
            System.out.println(hash+" "+look.yaw+" "+look.pitch);
        }
    }
}
