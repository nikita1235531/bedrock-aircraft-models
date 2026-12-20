package flightblocks;

/** Cosmetic client timeline in ticks, independent of render distance and frame rate. */
final class EngineLights {
    private float bus, previousBus, spool;
    private float left,right,oldLeft,oldRight;
    private float leftBurn,rightBurn,oldLeftBurn,oldRightBurn;
    private float leftHeat, rightHeat, previousLeftHeat, previousRightHeat;
    private static final float START=60; // Matches the three-second start samples.

    static float ease(float v){
        float t=Math.clamp(v,0f,1f);
        return t*t*(3-2*t);
    }

    EngineLights(boolean alreadyRunning) {
        if(alreadyRunning) {
            spool=START;
            left=right=oldLeft=oldRight=.34f;
            bus=previousBus=24;
        }
    }

    void tick(boolean occupied,boolean running) {
        previousBus=bus;
        oldLeft=left;
        oldRight=right;
        bus=Math.clamp(bus+(occupied || running ? 1 : -2),0,24);
        spool=running ? Math.min(START,spool+1) : 0;
        left=Math.max(0,Math.max(left-.02f,rise(spool)));
        right=Math.max(0,Math.max(right-.02f,rise(spool-12)));
    }

    void tickHeat(float power, boolean running, boolean leftDamaged, boolean rightDamaged) {
        float throttle = EngineLights.ease(power);
        float burner = EngineLights.ease(Throttle.burner(power));
        oldLeftBurn=leftBurn;
        oldRightBurn=rightBurn;
        leftBurn=advanceBurn(leftBurn,running&&!leftDamaged?burner:0);
        rightBurn=advanceBurn(rightBurn,running&&!rightDamaged?burner:0);
        float target = running ? .045f + .59f * throttle + .365f * burner : 0f;
        previousLeftHeat = leftHeat;
        previousRightHeat = rightHeat;
        leftHeat = approachHeat(leftHeat, !running || leftDamaged ? 0f : Math.max(target, left * .54f));
        rightHeat = approachHeat(rightHeat, !running || rightDamaged ? 0f : Math.max(target, right * .54f));
    }

    private static float advanceBurn(float current,float target){
        float next=current+(target-current)*(target>current?.24f:.18f);
        return next<.001f?0:next;
    }

    float burn(boolean right,float partial){
        return right?oldRightBurn+(rightBurn-oldRightBurn)*partial
                    :oldLeftBurn+(leftBurn-oldLeftBurn)*partial;
    }

    private static float approachHeat(float current, float target) {
        float next = current + (target - current) * (target > current ? .085f : .024f);
        return target == 0f && next < .005f ? 0f : next;
    }

    float heat(boolean right, float partial) {
        return right ? previousRightHeat + (rightHeat - previousRightHeat) * partial
                : previousLeftHeat + (leftHeat - previousLeftHeat) * partial;
    }

    float electrical(float partial) {
        return previousBus+(bus-previousBus)*partial;
    }

    float headlight(float partial,float gear) {
        return EngineLights.ease((electrical(partial)-10)/14)*EngineLights.ease(1-gear*10);
    }

    float vibration(float partial){
        if(spool==0 || spool>=START)return 0;
        float t=spool-1+partial;
        return .092f*EngineLights.ease(t/6)*EngineLights.ease((START-1-t)/30)
                *(float)Math.sin(t*1.83);
    }

    float ignition(boolean right,float partial) {
        return right ? oldRight+(this.right-oldRight)*partial : oldLeft+(left-oldLeft)*partial;
    }

    private static float rise(float t) {
        float heat=EngineLights.ease((t-3)/32);
        float flare=EngineLights.ease((t-5)/10)*(1-EngineLights.ease((t-15)/29));
        return .34f*heat+.48f*flare;
    }

    static float flash(float ticks) {
        float t=ticks%26;
        return EngineLights.ease(1-Math.min(Math.abs(t-3),Math.abs(t-9))/2.5f);
    }

    // Four 128px displays on the upper row. Keep the lower flight instruments available.
    void boot(int[] pixels) {
        if(bus>=24)return;
        for(int panel=0;panel<4;panel++) {
            float power=EngineLights.ease((bus-panel*4)/12);
            if(power>=1)continue;
            int gain=(int)(power*256);
            for(int y=0;y<128;y++) {
                int start=y*PanelPixels.SIZE+panel*128;
                for(int i=start;i<start+128;i++) {
                    int c=pixels[i];
                    pixels[i]=((((c&0xff00ff)*gain)>>>8)&0xff00ff) | (((c&0xff00)*gain>>8)&0xff00);
                }
            }
        }
    }
}
