import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/** UV atlas compiler for tools/raptor.py. Use from Standalone with java tools/RaptorAtlas.java. */
class RaptorAtlas {
    static final Random random=new Random(22);
    static final String path="resources/assets/flightblocks/textures/";
    static final BufferedImage atlas=new BufferedImage(1024,1024,BufferedImage.TYPE_INT_RGB);
    static Graphics2D g=atlas.createGraphics();
    static void color(int c){g.setColor(new Color(c));}
    static void rect(int c,int x,int y,int w,int h){color(c);g.fillRect(x,y,w,h);}
    static void line(int c,int x,int y,int u,int v){color(c);g.drawLine(x,y,u,v);}
    static void poly(int c,int... p){
        Polygon polygon=new Polygon();
        for(int i=0;i<p.length;i+=2)polygon.addPoint(p[i],p[i+1]);
        color(c);g.fillPolygon(polygon);
    }
    static void seam(int x,int y,int u,int v){
        line(0x75808d,x+1,y+1,u+1,v+1);
        line(0x48515f,x,y,u,v);
        int n=(int)Math.hypot(u-x,v-y)/12;
        for(int i=1;i<n;i++)rect(0x354250,(x+(u-x)*i/n+4)&~1,(y+(v-y)*i/n+4)&~1,2,2);
    }
    static void hatch(int x,int y,int w,int h){
        color(0x49525f);g.drawRoundRect(x,y,w,h,7,7);
        line(0x848d94,x+4,y+h+1,x+w-4,y+h+1);
        rect(0x3e454c,x+4,y+3,4,2);
    }
    static void insignia(int x,int y){
        int ink=0xa7adb3;
        rect(ink,x-39,y-6,78,13);
        rect(0x545e69,x-37,y-3,74,7);
        line(ink,x-37,y,x+37,y);
        color(ink);g.fillOval(x-17,y-17,35,35);
        color(0x505866);g.fillOval(x-15,y-15,31,31);
        Polygon star=new Polygon();
        for(int i=0;i<10;i++){
            double a=i*Math.PI/5, r=i%2==0?15:6;
            star.addPoint(x+(int)Math.round(Math.sin(a)*r),y-(int)Math.round(Math.cos(a)*r));
        }
        color(ink);g.fillPolygon(star);
    }
    static void glyph(String s,int x,int y,int scale){
        for(char c:s.toCharArray()){
            String bits=switch(c){
                case 'F'->"11111100001000011110100001000010000";
                case '0'->"01110100011000110001100011000101110";
                case '4'->"00010001100101010010111110001000010";
                case '2'->"11110000010000101110100001000011111";
                default->"0";
            };
            for(int i=0;i<bits.length();i++)if(bits.charAt(i)=='1')
                rect(0xb9bec1,x+i%5*scale,y+i/5*scale,scale,scale);
            x+=6*scale;
        }
    }
    static void coat(){
        // Low-contrast, stepped paint islands and smaller square variations.
        for(int y=0;y<1024;y+=4)for(int x=0;x<1024;x+=4){
            double v=Math.sin(.028*x+.019*y)+Math.sin(.016*x-.039*y)+.45*Math.sin(.056*x+.05*y);
            int k=(v>.66?-15:v>0?-7:0)+random.nextInt(7)-3;
            rect(0x626b79+k*0x010101,x,y,4,4);
        }
        for(int i=0;i<500;i++){
            int x=random.nextInt(510),y=random.nextInt(980);
            if(random.nextBoolean())line(0x656f7a,x,y,x+random.nextInt(13),y);
        }
        for(int y:new int[]{113,134,182,237,295,342,378,431,496,566,605,663,717,768,802}){
            seam(1,y,y<295?91:157,y);
        }
        for(int x:new int[]{45,71,112,148})seam(x,x<80?307:358,x,781);
        for(int y:new int[]{236,266,325,444,518,681})hatch(25,y,13,19);
        for(int x:new int[]{175,217,289,347,405,461}){
            seam(x,309+(int)(.658*(x-16)),x,655);
        }
        seam(143,396,497,629);seam(170,516,364,645);
        seam(181,652,494,652);seam(180,662,486,662);
        seam(143,753,284,841);
        for(int y:new int[]{435,462,539,575,614})hatch(126,y,16,19);
        for(int i=0;i<7;i++)line(0x384554,85,326+i*4,111,312+i*4);
        for(int i=0;i<6;i++)line(0x3b4149,60,659+i*4,104,660+i*4);
        for(int i=0;i<3;i++)hatch(228+56*i,670,38,10);
        poly(0xacafb1,58,277,76,281,70,291);
        poly(0x513f38,63,280,73,282,70,287);
        poly(0xbbc2c8,11,483,53,483,11,456);
        for(int i=0;i<3;i++)rect(0x3e4850,17+i*8,475,3,6);
        for(int i=0;i<3;i++)rect(0xacafb4,73,242+i*3,11,1);
        insignia(389,601);
        // FF / 042, unit shield and subdued stripes on the two canted fins.
        {
            int x=764;
            glyph("FF",x-33,223,6);
            glyph("042",x-26,273,3);
            poly(0xa6aeb4,x-14,189,x+14,189,x+10,207,x,214,x-10,207);
            poly(0x536070,x-11,192,x+11,192,x,209);
            poly(0xbec5cd,x-7,196,x+7,196,x,200);
        }
        for(int y:new int[]{145,316,348,369})seam(543,y,991,y);
        // Amber canopy is sampled independently of the paint and metal.
        for(int x=550;x<1024;x+=2){
            double u=(x-780)/182.;
            int k=(int)(27*Math.cos(u*2.35)+11*Math.sin(u*6));
            rect(0xa28659+k*0x010101,x,682,2,334);
        }
        poly(0xf6d792,650,784,661,772,685,773,674,784);
        poly(0xffe6af,670,767,687,756,737,757,717,768);
        poly(0xe1b76c,869,854,887,837,884,888,862,909);
        rect(0xffffff,0,0,9,9);
    }
    public static void main(String[] args)throws Exception{
        coat();g.dispose();
        // Preserve hard edges and the native 2x2 fasteners on the 1028 atlas.
        var skin=new BufferedImage(1028,1028,BufferedImage.TYPE_INT_RGB);
        var painter=skin.createGraphics();
        painter.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        painter.drawImage(atlas,0,0,1028,1028,null);
        painter.dispose();
        ImageIO.write(skin,"png",new File(path+"bedrock/vehicle/f22.png"));
        if(args.length==1 && "--skin-only".equals(args[0]))return;
        var icon=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
        g=icon.createGraphics();
        for(int i=0;i<2;i++){
            if(i==1){g.translate(64,0);g.scale(-1,1);}
            poly(0x374151,32,1,38,17,41,20,55,36,55,42,42,46,47,51,47,58,44,62,32,56);
            poly(0xb3bbc2,32,2,37,18,54,36,54,41,39,45,46,52,46,57,43,60,32,55);
            poly(0x677281,32,7,36,18,52,37,52,40,37,44,44,52,44,58,32,53);
            poly(0x414955,35,36,43,48,42,54,36,48);
            rect(0x242931,33,51,4,5);
            poly(0xffcb73,32,10,35,16,34,21,32,22);
        }
        g.dispose();ImageIO.write(icon,"png",new File(path+"item/f22.png"));
    }
}
