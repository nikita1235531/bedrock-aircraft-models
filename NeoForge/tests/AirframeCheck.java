package flightblocks;
public final class AirframeCheck {
    public static void main(String[] args) {
        for(int frames:new int[]{1,3,7}){
            FlightMotion state=new FlightMotion();
            state.animate(0,true,false,0,0,0);
            for(int i=1;i<=38*frames;i++){
                double t=(double)i/frames;
                state.animate(t,true,true,0,0,0);
                assert Math.abs(state.fold-t/38)<.00001;
            }
            state.animate(39,true,false,1,1,1);
            state.animate(40,true,false,.8f,1,1);
            assert state.wheel>0 && state.brake>0;
            for(int i=41;i<85;i++)state.animate(i,false,false,1,3,-3);
            assert state.fold==0 && state.turn==1 && state.pitch==-1 && state.flaps==1;
            assert state.compression==0 && state.brake==0;
        }
        assert StormMotion.glow(0)==0 && StormMotion.glow(-1)==0 && StormMotion.glow(6)==1;
        for(int i=0;i<30;i++)assert StormMotion.glow(i)<=StormMotion.glow(i+1);
        for (double origin : new double[]{-28.75, 0, 60, 135.5, 245.125}) {
            for (int t = 0; t <= StormMotion.END_FRAME; t++) {
                double y = origin + StormMotion.offsetY(t);
                assert StormMotion.complete(t, origin, y) == (t == 120);
                assert !StormMotion.complete(t, origin, origin + 60);
                assert StormMotion.offsetY(t) >= -60;
                if (t > 0) assert StormMotion.offsetY(t) <= StormMotion.offsetY(t - 1);
                if (t < StormMotion.END_FRAME) assert StormMotion.offsetY(t) > -60;
                else assert StormMotion.offsetY(t) == -60;
                assert (t == 120 || StormMotion.glow(t - StormMotion.END_FRAME) == 0);
            }
        }
        for (int fps : new int[]{30, 60, 144}) {
            float release = 256f;
            double previous = release;
            for (int i = 0; i <= 6 * fps; i++) {
                float age = i * 20f / fps;
                // Simulate a delayed spawn position followed by a packet with the final height.
                double measured = age < 40 ? release : release - 60;
                double height = StormMotion.displayHeight(age, release, measured);
                assert height <= previous && previous - height < 16.0 / fps : height;
                if (i == 3 * fps) assert Math.abs(height - 226) < .001;
                previous = height;
            }
            assert previous == 196;
        }
        assert StormMotion.displayHeight(30, Float.NaN, 123) == 123;
        assert StormMotion.displayHeight(124, 256, 200) == 198;
        assert StormMotion.displayHeight(128, 256, 200) == 200;
        System.out.println("Motion, fold, lights timing and smooth client descent OK");
    }
}
