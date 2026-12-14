package flightblocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.Vec2;

public final class ViewCheck {
    public static void main(String[] args) throws Exception {
        for(int fps : new int[]{30,60,144}){
            var v=new ViewTransition();
            var a=new Vec3(0,0,9);
            var b=new Vec3(0,0,-12);
            v.sample(0,1,a,new Vec2(179,0));
            for(int i=0;i<=fps;i++){
                var prev=v.offset();
                v.sample(1,2+i/(double)fps,b,new Vec2(-179,10));
                assert v.offset().length()>8.999;
                assert v.offset().distanceTo(prev)<150.0/fps;
                assert Math.abs(v.heading().x-180)<1.001;
                if(i==0)assert v.offset().distanceTo(a)<.00001;
            }
            assert v.offset().distanceTo(b)<.00001;
            v.sample(2,3.01,a,new Vec2(0,0));
            v.sample(2,3.23,a,new Vec2(0,0));
            var m=v.offset();
            v.sample(3,3.23,b,new Vec2(67,0));
            assert v.offset().distanceTo(m)<.00001;
            System.out.println("Smooth and interrupted camera cuts OK: "+fps);
        }
        assert IntroPose.tilt(0)==0 && IntroPose.tilt(120)==0;
        assert IntroPose.tilt(30)<0;
        ModelCard card=new ModelCard();
        card.press();
        card.rotate(90,2000);
        card.zoom(10);
        card.release();
        assert !card.held;
        card.reset();
        var loader=ViewCheck.class.getClassLoader();
        Class<?> tablet=Class.forName("flightblocks.TabletView",false,loader);
        assert tablet.getSuperclass().getName().equals("ru.player.cruisemissiles.client.gui.MapScreen");
        Class<?> terrain=Class.forName("ru.player.cruisemissiles.client.gui.TabletTerrainMap",false,loader);
        terrain.getMethod("draw",net.minecraft.client.gui.GuiGraphics.class,int.class,int.class,int.class,int.class,double.class,double.class,double.class);
        terrain.getMethod("tick",net.minecraft.client.multiplayer.ClientLevel.class,int.class,int.class,double.class,double.class,double.class,boolean.class);
        System.out.println("Model controls and AMW tablet linkage OK");
    }
}
