package flightblocks;

/** Client presentation only. Interpolate sparse updates without rewinding a pose. */
final class VisualTimeline {
    private double last=Double.NaN;
    private float visible;
    static float light(float age) {
        float fade = Math.clamp((age - StormMotion.END_FRAME) / 16f, 0f, 1f);
        return fade * fade * (3f - 2f * fade);
    }

    float sample(double now,float frame){
        if(Double.isNaN(last)){
            last=now;
            visible=Math.max(0,frame);
        } else if(now>last){
            float dt=(float)(now-last);
            last=now;
            float target=Math.max(visible,frame);
            float step=dt*Math.clamp(1f+(target-visible-dt)*.1f,.85f,1.20f);
            visible=Math.abs(frame-(visible+dt))<.001f ? Math.max(visible,frame) : Math.max(visible,Math.min(frame+1f,visible+step));
        }
        return visible;
    }
}
