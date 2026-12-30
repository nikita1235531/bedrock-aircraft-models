package flightblocks;

/** Local-space translucent flame shells. The origin is the model's exhaust pivot. */
final class Afterburner {
    private static float ease(float t){t=Math.clamp(t,0f,1f);return t*t*(3-2*t);}
    enum Plume {
        M88(3.65f,.78f,32f,1.18f,18),
        MIG(3.85f, 1f, 35f, 1f, 0),
        FLANKER(4.55f, 1.09f, 29f, .86f, 28),
        FENCER(3.18f, .93f, 39f, 1.14f, -23);

        final float length, width, spacing, rate;
        final int blueShift;
        Plume(float length, float width, float spacing, float rate, int blueShift) {
            this.length = length;
            this.width = width;
            this.spacing = spacing;
            this.rate = rate;
            this.blueShift = blueShift;
        }
    }

    interface Vertex {
        void emit(float x,float y,float z,int red,int green,int blue,int alpha);
    }
    private static final int SIDES=8;
    private static final float[] X=new float[SIDES],Y=new float[SIDES];
    static {
        for(int i=0;i<SIDES;i++){
            X[i]=(float)Math.cos(i*2*Math.PI/SIDES);
            Y[i]=(float)Math.sin(i*2*Math.PI/SIDES);
        }
    }

    static void draw(float flame,float time,int detail,float viewX,float viewY,Vertex out) {
        draw(Plume.MIG, flame, time, detail, viewX, viewY, out);
    }

    static void draw(Plume plume, float flame, float time, int detail, float viewX, float viewY, Vertex out) {
        if(flame<=.005f)return;
        time *= plume.rate;
        float length=plume.length*(.16f+.96f*flame)*(1+.012f*sin(time*.78f)+.009f*sin(time*1.83f));
        float width=(.23f+.105f*flame)*plume.width;
        int step=1<<detail;
        // The bright cells stay near the nozzle while small ripples travel downstream.
        for(int layer=0;layer<(detail==0?3:2);layer++){
            shell(plume,out,time,flame,length,width,step,layer,viewX,viewY);
        }
    }

    private static float sin(float x){return (float)Math.sin(x);}

    private static void shell(Plume plume,Vertex out,float time,float flame,float length,float width,int step,
                              int layer,float viewX,float viewY) {
        float oldRadius=0,oldZ=0,oldX=0,oldY=0,oldAlpha=0;
        int oldRed=0,oldGreen=0,oldBlue=0;
        float phase=.22f*sin(time*.48f);
        int around=Math.min(step,2); // never flatter than a square
        for(int j=0;j<=32;j+=step){
            float t=j/32f;
            float wave=sin(43*t-time*1.31f);
            float cell = .5f + .5f * sin(plume.spacing * t + phase - 1.3f);
            float diamond = cell * cell;
            float cool = ease(t * 2.9f);
            float fade=(1-t)*(1-t);
            float jitter=t*t*width*.17f;
            float x=jitter*sin(27*t-time*1.15f),y=jitter*sin(34*t-time*.83f);
            float z=length*t;
            float warm=ease(1-t*3.4f);
            float radius,alpha;
            int red,green,blue;
            if(layer==0){
                radius=width*(.14f+.43f*cell)*(1-.42f*t);
                alpha = (20 + 160 * diamond + 54 * warm) * fade;
                red = (int) (255 - 54 * cool);
                green = (int) (229 - 48 * cool);
                blue = (int) (159 + 96 * cool);
            }else if(layer==1){
                radius=width*(.83f+.1f*(1-cell)+.06f*t*wave)*(1-.25f*t);
                alpha = (67 + 31 * diamond + 9 * wave) * (1 - t) * (1 - .45f * t);
                red = (int) (108 + 143 * warm); green = (int) (127 + 27 * warm); blue = (int) (255 - 199 * warm);
            }else{
                radius=width*(1+.31f*t+.07f*t*wave);
                alpha = (32 + 6 * wave) * fade;
                red=(int)(140+98*warm);green=90;blue=(int)(255-180*warm);
            }
            blue = Math.clamp(blue + plume.blueShift, 0, 255);
            red = Math.clamp(red - plume.blueShift / 2, 0, 255);
            // Amber core remains visible against a bright daytime sky.
            red=Math.min(255,red+55);
            blue=(int)(blue*.86f);
            alpha=Math.min(255f,alpha*flame*.93f);
            if(j>0){
                for(int i=0;i<SIDES;i+=around){
                    int k=(i+around)%SIDES;
                    float a=angle(i,viewX,viewY),b=angle(k,viewX,viewY);
                    out.emit(oldX+X[i]*oldRadius,oldY+Y[i]*oldRadius,oldZ,oldRed,oldGreen,oldBlue,Math.round(a*oldAlpha));
                    out.emit(oldX+X[k]*oldRadius,oldY+Y[k]*oldRadius,oldZ,oldRed,oldGreen,oldBlue,Math.round(b*oldAlpha));
                    out.emit(x+X[k]*radius,y+Y[k]*radius,z,red,green,blue,Math.round(b*alpha));
                    out.emit(x+X[i]*radius,y+Y[i]*radius,z,red,green,blue,Math.round(a*alpha));
                }
            }
            oldRadius=radius;oldZ=z;oldX=x;oldY=y;oldAlpha=alpha;
            oldRed=red;oldGreen=green;oldBlue=blue;
        }
    }

    // Fade tangential faces so the edge of each translucent layer disappears.
    private static float angle(int i,float x,float y) {
        float dot=X[i]*x+Y[i]*y;
        return .035f+.965f*dot*dot;
    }
}
