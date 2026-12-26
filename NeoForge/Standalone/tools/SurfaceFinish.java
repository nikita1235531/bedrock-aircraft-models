import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/**
 * Bake the exterior finish once from the unweathered 59d34ab release.
 * Run from Standalone, with a copy of that JAR as the sole argument.
 * Only exterior atlas texels are written. No runtime mesh or UV changes.
 */
public final class SurfaceFinish {
    static final int SIZE=1024;
    static final Path TEXTURES=Path.of("resources/assets/flightblocks/textures");
    static final String[] IDS={"mig_29","mig_29_ua","su_24m","su_24m_ua","su_30","su_33","su_34","rafale_c","f16c","f22"};
    static final String[] PANELS={"airframe","pilot_shell_body","pilot_spine","pilot_intake_","pilot_fairing_",
        "duct_","pilot_wing_","pilot_fin_","move_fb_tail_","move_fb_rudder_","move_fb_ail","move_fb_flap_",
        "move_fb_canard_","move_fb_flex_","move_fb_midwing_","move_fb_sweep_","move_fb_tip_","move_fb_fold_",
        "move_fb_brake_","leading_edge_","aft_fairing_","strake_","turtledeck","intake"};
    final String id;
    final boolean projected;
    final BufferedImage skin;
    final byte[] mask=new byte[SIZE*SIZE];
    double portX,portY,portZ;

    SurfaceFinish(ZipFile jar,String id)throws IOException{
        this.id=id;
        String model=id.replace("_ua","");
        projected=model.equals("rafale_c")||model.equals("su_24m");
        try(var in=jar.getInputStream(jar.getEntry("assets/flightblocks/textures/bedrock/vehicle/"+id+".png"))){
            skin=ImageIO.read(in);
        }
        if(skin.getWidth()!=SIZE||skin.getHeight()!=SIZE)throw new IOException(id);
        var entry=jar.getEntry("assets/flightblocks/aircraft/"+model+".mesh");
        // Resolve UV ownership first. Reused swatches, decals, interiors, gear and lights stay untouched.
        for(int pass=0;pass<2;pass++){
            try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(jar.getInputStream(entry))))){
                for(int n=in.readInt();n>0;n--){
                    String part=in.readUTF();in.readUTF();
                    float px=in.readFloat(),py=in.readFloat(),pz=in.readFloat();
                    if(part.equals("move_fb_jet_l")){portX=abs(px);portY=py;portZ=pz;}
                    int material=in.readInt(),count=in.readInt();
                    boolean shell=false;
                    for(String prefix:PANELS)if(part.startsWith(prefix)){shell=true;break;}
                    if(material!=0||part.contains("breakcap")||part.startsWith("move_fb_tip_rail_")){
                        in.skipNBytes(count*36L);
                        continue;
                    }
                    for(int i=0;i<count;i+=4){
                        float[][] q=new float[4][9];
                        for(float[] v:q){
                            for(int j=0;j<9;j++)v[j]=in.readFloat();
                            v[3]*=SIZE;v[4]*=SIZE;
                        }
                        boolean paint=shell&&!label(q);
                        triangle(q[0],q[1],q[2],paint,pass);
                        triangle(q[0],q[2],q[3],paint,pass);
                    }
                }
            }
        }
        serviceLabels();
        ImageIO.write(skin,"png",TEXTURES.resolve("bedrock/vehicle/"+id+".png").toFile());
    }

    // Small paired maintenance IDs. UV islands on the imported wings rotate or
    // reverse independently, so each origin and reading direction is explicit.
    void stencil(int u,int v,int along,int down,boolean right){
        String[] prefix={"010000000100","101000001100","111011100100","101000000100","101000001110"};
        String[] digit=right?new String[]{"111","001","111","100","111"}:new String[]{"010","110","010","010","111"};
        for(int y=0;y<5;y++)for(int x=0;x<19;x++){
            boolean bar=x>16;
            if(!bar&&(x>=15||(prefix[y]+digit[y]).charAt(x)=='0'))continue;
            int i=u+(along==0?down*y:along*x),j=v+(along==0?down*x:abs(along)*y);
            int color=skin.getRGB(i,j);
            if((color>>>24)!=255)throw new IllegalStateException(id+" label outside paint");
            int ink=bar?0xc19754:id.equals("su_34")?0xb5bfc6:0x27323b;
            double opacity=bar?.76:.56;
            skin.setRGB(i,j,tint(color,opacity*((ink>>16&255)-(color>>16&255)),
                opacity*((ink>>8&255)-(color>>8&255)),opacity*((ink&255)-(color&255))));
        }
    }

    void serviceLabels(){
        switch(id.replace("_ua","")){
            case "rafale_c" -> {stencil(611,476,0,1,true);stencil(611,226,0,1,false);}
            case "su_24m" -> {stencil(645,510,0,1,true);stencil(645,192,0,1,false);}
            case "mig_29" -> {stencil(103,134,-1,1,true);stencil(43,160,-1,1,false);}
            case "su_30" -> {stencil(111,135,0,1,true);stencil(137,39,0,-1,false);}
            case "su_33" -> {stencil(193,124,0,1,true);stencil(64,222,0,-1,false);}
            case "su_34" -> {stencil(106,132,0,1,true);stencil(133,40,0,-1,false);}
            case "f16c" -> {stencil(453,408,-1,1,true);stencil(251,422,-1,1,false);}
            case "f22" -> {stencil(103,230,0,1,true);stencil(63,248,0,-1,false);}
        }
    }

    boolean label(float[][] q){
        if(projected&&q[0][3]>=928)return true;
        // A transparent border generally identifies a separate insignia layer.
        for(float[] v:q)if((skin.getRGB(clamp((int)v[3],0,1023),clamp((int)v[4],0,1023))>>>24)<255)return true;
        return false;
    }

    void triangle(float[] a,float[] b,float[] c,boolean paint,int pass){
        if(!paint&&pass==1)return;
        double u=b[3]-a[3],v=b[4]-a[4],s=c[3]-a[3],t=c[4]-a[4],det=u*t-v*s;
        if(abs(det)<.01)return;
        int x0=max(0,(int)min(a[3],min(b[3],c[3]))),x1=min(1023,(int)max(a[3],max(b[3],c[3])));
        int y0=max(0,(int)min(a[4],min(b[4],c[4]))),y1=min(1023,(int)max(a[4],max(b[4],c[4])));
        for(int j=y0;j<=y1;j++)for(int i=x0;i<=x1;i++){
            int index=j*SIZE+i;
            if(mask[index]<0||(projected&&i>=928))continue;
            double du=i+.5-a[3],dv=j+.5-a[4];
            double wb=(du*t-dv*s)/det,wc=(dv*u-du*v)/det,wa=1-wb-wc;
            if(min(wa,min(wb,wc))<-.00001)continue;
            if(pass==0){
                if(!paint||abs(det)<2)mask[index]=-1;
                else if(mask[index]<12)mask[index]++;
                continue;
            }
            if(mask[index]>8)continue;
            int rgb=skin.getRGB(i,j);
            if((rgb>>>24)==255){
                double x=abs(wa*a[0]+wb*b[0]+wc*c[0]),y=wa*a[1]+wb*b[1]+wc*c[1],z=wa*a[2]+wb*b[2]+wc*c[2];
                skin.setRGB(i,j,finish(rgb,x,y,z,abs(a[6]),i,j));
            }
            mask[index]=-1;
        }
    }

    static double rand(int x,int y){
        int n=x*0x7feb352d+y*0x846ca68b;
        n=(n^(n>>>16))*0x45d9f3b;
        return ((n^(n>>>16))&65535)/65535.0;
    }
    static double dist(double value,double period){return abs(IEEEremainder(value,period));}
    static int tint(int rgb,double r,double g,double b){
        return 0xff000000|clamp((int)round((rgb>>16&255)+r),0,255)<<16|
            clamp((int)round((rgb>>8&255)+g),0,255)<<8|clamp((int)round((rgb&255)+b),0,255);
    }

    int finish(int rgb,double x,double y,double z,double up,int i,int j){
        int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;
        if(id.equals("f16c")&&r>155)return rgb;
        if(r<37||r>211||g<45||b<45||r>g+18||g>b+18||b>r+117)return rgb;
        // Use the physical fore/aft axis even on rotated and mirrored islands.
        double grain=rand(i,j);
        double lateral=up>.60?x:y;
        int strip=(int)floor(lateral*29);
        double patina=rand((int)floor(z*1.7),strip);
        double tone=grain<.07?-4:grain>.94?4:0;
        tone+=patina<.06?-5:patina>.95?3:0;
        double aft=portZ-z,rad=hypot(x-portX,y-portY);
        double heat=clamp(1.0-(aft-.45)/2.05,0,1)*clamp((1.14-rad)*2.3,0,1);
        if(aft<-.55||y<1.1)heat=0;
        tone-=heat*(24+8*patina);
        if(y>1.3&&z<portZ-.4){
            // Short service bays and their two staggered rows of flush fasteners.
            double seam=dist(z+.07,1.56);
            double rib=dist(lateral+.02,.78);
            boolean wing=x>2.25&&up>.65;
            if(seam<.014&&(wing||x<2.1))tone-=projected?16:12;
            else if(seam<.042&&IEEEremainder(z+.07,1.56)>0)tone+=8;
            if(seam<.09&&seam>.055&&dist(lateral,.16)<.023)tone-=projected?25:17;
            if(wing&&rib<.015&&seam>.22)tone-=9;
            // Small inspection covers on the upper wing, kept clear of the tips.
            if(wing&&x<4.2&&z>-.5&&z<5.4){
                double dx=x-3.04,dz=z-(id.equals("f22")?2.54:2.08);
                double ring=hypot(dx,dz);
                if(abs(ring-.19)<.022)tone-=30;
                else if(ring<.17)tone-=9;
                if(abs(ring-.132)<.025&&dist(atan2(dx,dz),PI/3)<.13)tone-=52;
                if(abs(dx)<.026&&abs(dz)<.068)tone+=22;
                if(abs(dx-.37)<.026&&abs(dz)<.44)tone-=22;
            }
            // Latches, painted registration ticks and exhaust streaks on the engine covers.
            if(x<2.3&&abs(x-portX)<.56&&aft>1.2&&aft<4.6&&up>.64){
                double w=x-portX;
                if(abs(w+.24)<.022)tone-=17;
                if(w>-.215&&w<.12&&aft>2.48&&aft<3.12){
                    if(dist(aft-2.51,.105)<.027)tone-=43;
                    else tone+=12;
                }
                if(abs(w-.20)<.035&&aft>2.45&&aft<2.68)return tint(rgb,35,9,-45);
                if(w>-.22&&w<.12&&aft<2.48)tone-=(2.48-aft)*patina*11;
            }
        }
        return tint(rgb,tone+9*heat,tone+2*heat,tone-4*heat);
    }

    // Four variants share one cutout atlas. Pale chipped paint borders the torn metal.
    static void impacts()throws IOException{
        var sheet=new BufferedImage(128,32,BufferedImage.TYPE_INT_ARGB);
        for(int k=0;k<4;k++){
            for(int y=0;y<32;y++)for(int x=0;x<32;x++){
                int u=x+32*k;
                double dx=x-15.5,dy=y-15.5;
                double angle=atan2(dy,dx);
                double jitter=rand(u,y);
                double radius=hypot(dx,dy)*(1+.12*sin(5*angle+k)+.08*cos(8*angle+2*k))+.95*jitter;
                double ray=pow(max(0,cos((5+k)*angle+2*k+radius*.12)),12);
                double edge=radius-ray*4;
                int color;
                if(radius<4.2)color=0x0d0e12;
                else if(radius<5.4)color=dy<dx*.4?0x252329:0x585559;
                else if(radius<6.65+.65*ray)color=dy<dx*.4?0xd4cdc0:0x918880;
                else if(edge<6.9)color=0x322c2e;
                else if(edge<9.0)color=0x463c38;
                else if(edge<10.5+2*jitter)color=jitter>.78?0xb7b2aa:0x565052;
                else if(edge<14&&jitter>.94)color=0x5d5a58;
                else continue;
                double delta=(jitter-.5)*(radius<4.2?8:28);
                sheet.setRGB(u,y,tint(color,delta,delta,delta));
            }
        }
        ImageIO.write(sheet,"png",TEXTURES.resolve("bedrock/wreck/impact.png").toFile());
    }

    public static void main(String[] args)throws Exception{
        try(ZipFile jar=new ZipFile(args[0])){
            impacts();
            for(String id:IDS)new SurfaceFinish(jar,id);
        }
    }
}
