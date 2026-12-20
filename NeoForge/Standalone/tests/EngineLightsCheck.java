package flightblocks;

public class EngineLightsCheck {
    public static void main(String[] args) {
        var lights=new EngineLights(false);
        var pixels=new int[PanelPixels.SIZE*PanelPixels.ROWS];
        assert lights.headlight(1,0)==0;
        for(int t=1;t<=60;t++) {
            float before=lights.ignition(false,1);
            lights.tick(true,true);
            assert lights.ignition(false,0)==before;
            assert Math.abs(lights.ignition(false,.5f)-(before+lights.ignition(false,1))/2)<.00001f;
            if(t==12) {
                assert lights.ignition(false,1)>.25f && lights.ignition(true,1)==0;
                java.util.Arrays.fill(pixels,0xffffff);
                lights.boot(pixels);
                assert pixels[0]==0xffffff && pixels[128]>pixels[256] && pixels[384]==0;
                assert pixels[128*512]==0xffffff;
            }
        }
        assert lights.headlight(1,0)==1 && lights.headlight(1,.1f)==0;
        assert lights.ignition(true,1)==lights.ignition(false,1);
        assert EngineLights.flash(3)==1 && EngineLights.flash(9)==1 && EngineLights.flash(13)==0;
        for(int t=1;t<=30;t++) {
            lights.tick(false,false);
            assert lights.ignition(true,1)<=lights.ignition(true,0);
        }
        assert lights.headlight(1,0)==0 && lights.ignition(true,1)==0;
        for(int t=1;t<=12;t++)lights.tick(true,true);
        assert lights.ignition(false,1)>0 && lights.ignition(true,1)==0;
        var plume = new EngineLights(true);
        plume.tickHeat(1f,true,false,false);
        assert plume.burn(false,1)==0;
        plume.tickHeat(1.1f,true,false,true);
        assert plume.burn(false,0)==0 && plume.burn(false,.5f)>0;
        assert plume.burn(false,.5f)<plume.burn(false,1) && plume.burn(true,1)==0;
        for(int i=0;i<30;i++)plume.tickHeat(1.1f,true,false,false);
        assert plume.burn(true,1)>.99f;
        plume.tickHeat(1.1f,false,false,false);
        assert plume.burn(true,1)>0 && plume.burn(true,1)<plume.burn(true,0);
        for(int i=0;i<50;i++)plume.tickHeat(0,false,false,false);
        assert plume.burn(true,1)==0 && plume.burn(false,1)==0;
        var thermal = new EngineLights(true);
        thermal.tickHeat(1.42f, true, false, false);
        assert thermal.heat(false, 0) == 0;
        assert thermal.heat(false, .5f) > 0 && thermal.heat(false, .5f) < thermal.heat(false, 1);
        for (int tick = 0; tick < 60; tick++) thermal.tickHeat(1.42f, true, false, false);
        assert thermal.heat(false, 1) > .99f;
        for (int tick = 0; tick < 40; tick++) thermal.tickHeat(1.42f, true, false, true);
        assert thermal.heat(true, 1) > .3f && thermal.heat(true, 1) < .5f;
        assert thermal.heat(false, 1) > .99f;
        for (int tick = 0; tick < 240; tick++) thermal.tickHeat(0, false, false, true);
        assert thermal.heat(false, 1) == 0 && thermal.heat(true, 1) == 0;

        var flying=new EngineLights(true);
        assert flying.ignition(false,0)==.34f && flying.electrical(0)==24;
    }
}
