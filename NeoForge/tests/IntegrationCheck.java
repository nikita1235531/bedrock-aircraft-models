package flightblocks;

import net.minecraft.world.phys.Vec3;
import java.util.Arrays;

public final class IntegrationCheck {
    public static void main(String[] args) throws Exception {
        var own=java.util.UUID.randomUUID();
        var pilot=java.util.UUID.randomUUID();
        var other=java.util.UUID.randomUUID();
        var rival=java.util.UUID.randomUUID();
        assert !MapContact.foreign("flightblocks/"+own+"/"+rival+"/12",own,pilot);
        assert !MapContact.foreign("flightblocks/"+other+"/"+pilot+"/12",own,pilot);
        assert !MapContact.foreign("flightblocks/pending/12",own,pilot);
        assert !MapContact.foreign(null,own,pilot);
        assert MapContact.foreign("flightblocks/"+other+"/"+rival+"/12",own,pilot);
        for(int bits=0;bits<16;bits++)
            assert MapContact.available((bits&1)!=0,(bits&2)!=0,(bits&4)!=0,(bits&8)!=0)==(bits==9);
        assert StoreRelease.PREVIEW_TICKS==4;
        var loader=IntegrationCheck.class.getClassLoader();
        Class<?> flight=Class.forName("flightblocks.AmwInterceptor",false,loader);
        assert flight.getSuperclass().getName().equals("ru.player.cruisemissiles.entity.Buk9M317MissileEntity");
        assert flight.getMethod("tick").getDeclaringClass()==flight.getSuperclass();
        assert flight.getMethod("drivenFlightTick",net.minecraft.server.level.ServerLevel.class)
                .getDeclaringClass()==flight.getSuperclass();
        var bridge=Class.forName("flightblocks.StoreRelease",false,loader);
        assert bridge.getSuperclass().getSimpleName().equals("MissileProjectile");
        assert bridge.getMethod("tick").getDeclaringClass()==bridge;
        assert MapPin.parseXYZ("-640","72","2815").equals(new MapPin(-640,72,2815));
        for (String invalid : new String[]{"", " ", "-", "3.6", "5 2"}) {
            try { MapPin.parseXYZ("20",invalid,"51"); throw new AssertionError(invalid); }
            catch (IllegalArgumentException expected) {}
        }
        assert HudText.russian("86 KM/H").equals("86 КМ/Ч");
        assert HudText.russian("-16m/s").equals("-16м/с");
        assert HudText.russian("NO POWER!").equals("НЕТ ПИТАНИЯ");
        assert HudText.russian("Storm").equals("Storm");
        PanelPixels screen=new PanelPixels();
        int[] hashes=new int[3];
        for(int i=0;i<3;i++){
            screen.russian=i==1;
            screen.draw(1,2,3,4,500,700,25,.5,.75,1,128,false);
            hashes[i]=Arrays.hashCode(screen.pixels);
        }
        assert hashes[0]!=hashes[1] && hashes[0]==hashes[2];
        for(int i=-95;i<=95;i++){
            Vec3 offset=ChaseView.trailing(new Vec3(0,0,1),i*.01);
            assert Math.abs(offset.length()-10)<1e-6;
        }
        System.out.println("AMW linkage, coordinates, language switch and F5 distance OK");
    }
}
