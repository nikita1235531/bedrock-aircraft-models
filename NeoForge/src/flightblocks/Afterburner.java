package flightblocks;

/** Local-space translucent flame shells. The origin is the model's exhaust pivot. */
final class Afterburner {
    interface Vertex {
        void emit(float x,float y,float z,int red,int green,int blue,int alpha);
    }
    private static final int SIDES=16;
    private static final float[] X=new float[SIDES],Y=new float[SIDES];
    static {
        for(int i=0;i<SIDES;i++){
            X[i]=(float)Math.cos(i*2*Math.PI/SIDES);
            Y[i]=(float)Math.sin(i*2*Math.PI/SIDES);
        }
    }

    static void draw(float flame,float time,int detail,Vertex out) {
        if(flame<=.005f)return;
        float length=3.65f*flame*(1+.035f*(float)Math.sin(time*1.14)+.018f*(float)Math.sin(time*2.7));
        float width=.23f+.105f*flame;
        // Draw the luminous core before the cooler outer layers.
        int step=1<<detail;
        shell(out,time,flame,length*.58f,width*.64f,step,255,208,145,164);
        shell(out,time,flame,length,width,step,100,158,255,110);
        if(detail==0)shell(out,time,flame,length*1.08f,width*1.29f,step,146,78,255,42);
    }

    private static void shell(Vertex out,float time,float flame,float length,float width,int step,
                              int r,int g,int b,int opacity) {
        float z=0,radius=width;
        int alpha=Math.round(flame*opacity);
        for(int j=step;j<=20;j+=step){
            float t=j/20f;
            float wave=(float)Math.sin(19*t-.45*time);
            float nextZ=length*t;
            float nextRadius=width*(1-t*t)*(1+.12f*wave);
            int nextAlpha=Math.round(flame*opacity*(1-t)*(.87f-.13f*wave));
            for(int i=0;i<SIDES;i+=step){
                int k=(i+step)%SIDES;
                out.emit(X[i]*radius,Y[i]*radius,z,r,g,b,alpha);
                out.emit(X[k]*radius,Y[k]*radius,z,r,g,b,alpha);
                out.emit(X[k]*nextRadius,Y[k]*nextRadius,nextZ,r,g,b,nextAlpha);
                out.emit(X[i]*nextRadius,Y[i]*nextRadius,nextZ,r,g,b,nextAlpha);
            }
            z=nextZ;
            radius=nextRadius;
            alpha=nextAlpha;
        }
    }
}
