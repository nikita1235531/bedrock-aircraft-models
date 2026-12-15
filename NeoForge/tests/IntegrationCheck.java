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
        int[] sequence = {0,0,0,0,1,2,3,4,5};
        for(int i=1;i<=sequence.length;i++){
            assert StoreRelease.Preview.frame(true,i)==sequence[i-1];
            assert StoreRelease.Preview.frame(false,i)==i;
        }
        var loader=IntegrationCheck.class.getClassLoader();
        Class<?> flight=Class.forName("flightblocks.AmwInterceptor",false,loader);
        assert flight.getSuperclass().getName().equals("ru.player.cruisemissiles.entity.Buk9M317MissileEntity");
        assert flight.getMethod("tick").getDeclaringClass()==flight.getSuperclass();
        assert flight.getMethod("drivenFlightTick",net.minecraft.server.level.ServerLevel.class)
                .getDeclaringClass()==flight;
        assert flight.getSuperclass().getMethod("drivenFlightTick",net.minecraft.server.level.ServerLevel.class)!=null;
        assert FlightScale.kmh(1)==72 && FlightScale.kmh(4.5)==324;
        int radius=64;
        for(int next:new int[]{128,256,512,1024,2048,4096,8192,18000,64}){
            radius=FlightScale.next(radius);
            assert radius==next;
        }
        assert FlightScale.visible(0,1024,0) && !FlightScale.visible(0,1025,0);
        for(int kind:new int[]{1,2,3,-1,-2,-3}){
            assert FlightScale.visible(kind,10800,14400);
            assert !FlightScale.visible(kind,10801,14400);
        }
        assert FlightScale.label(-2).equals("r73") && FlightScale.label(1).equals("r27");
        assert FlightScale.limit(true)==4000 && FlightScale.limit(false)==8000;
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
