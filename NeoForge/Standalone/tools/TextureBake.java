import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/** Compile UV paint from the last ungraded sheets in 0.13.8. Run from Standalone. */
public class TextureBake {
    static final Path ROOT=Path.of("resources/assets/flightblocks");
    static final Path OUT=ROOT.resolve("textures");
    static final String[] PLANES={"mig_29","mig_29_ua","su_24m","su_24m_ua","su_30","su_33","su_34","rafale_c","f16c","f22"};
    static int clip(int v){return Math.clamp(v,0,255);}
    static int rgb(int r,int g,int b){return 0xff000000|clip(r)<<16|clip(g)<<8|clip(b);}
    static int shade(int c,int v){return rgb((c>>16&255)+v,(c>>8&255)+v,(c&255)+v);}
    static int mix(int a,int b,int percent){
        int value=0;
        for(int i=0;i<24;i+=8)
            value|=(((a>>i&255)*(100-percent)+(b>>i&255)*percent+50)/100)<<i;
        return value;
    }
    static BufferedImage source(ZipFile jar,String file)throws IOException{
        var entry=jar.getEntry("assets/flightblocks/textures/"+file+".png");
        try(var stream=jar.getInputStream(entry)){
            var img=ImageIO.read(stream);
            var out=new BufferedImage(img.getWidth(),img.getHeight(),BufferedImage.TYPE_INT_ARGB);
            out.setRGB(0,0,img.getWidth(),img.getHeight(),img.getRGB(0,0,img.getWidth(),img.getHeight(),null,0,img.getWidth()),0,img.getWidth());
            return out;
        }
    }
    static void save(BufferedImage img,String file)throws IOException{
        ImageIO.write(img,"png",OUT.resolve(file+".png").toFile());
    }
    // Preserve cutouts. A one-texel colour guard prevents dark fringes with filtering.
    static void guard(BufferedImage image){
        int w=image.getWidth(),h=image.getHeight();
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            if(image.getRGB(x,y)>>>24!=0)continue;
            int c=0;
            if(x>0)c=image.getRGB(x-1,y);
            if(c>=0&&x+1<w)c=image.getRGB(x+1,y);
            if(c>=0&&y>0)c=image.getRGB(x,y-1);
            if(c>=0&&y+1<h)c=image.getRGB(x,y+1);
            if(c<0)image.setRGB(x,y,c&0xffffff);
        }
    }
    // Change the aircraft paint bands while retaining the source panel values,
    // stencils, dielectric covers, exposed metal, glass masks and tyre rubber.
    static int paint(String id,int c,int x,int y){
        int r=c>>16&255,g=c>>8&255,b=c&255;
        int range=Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b));
        boolean neutral=range<23&&g>56&&g<200;
        return switch(id){
            case "su_30" -> {
                if(y<160&&x<285&&r>135&&r>=b)yield shade(0x697f92,(r-224)/3);
                if(r>135&&g>58&&g<160&&r>g+55&&g>b+32)yield shade(0x697f92,(r-224)/3);
                if(neutral)yield shade(0x53677c,(g-74)*4/5);
                yield c;
            }
            case "su_34" -> {
                if(b>r+22&&g>r+28&&b>145)yield mix(c,shade(0x91b3c2,g-193),68);
                if(g>=40&&g<100&&b-g>=6&&b-g<19&&Math.abs(r-g)<6)
                    yield shade(0x495f71,g-66);
                yield c;
            }
            case "su_33" -> b>r+34&&g>r+18&&g>90?
                mix(c,shade(0x91adbf,(g-180)*4/5),58):c;
            case "mig_29" -> neutral?shade(0x839295,g-138):c;
            case "mig_29_ua" -> {
                if(!neutral)yield c;
                int tile=((x/32)*31+(y/24)*13+(x/12)*7+(y/12)*3)%17;
                int base=tile<3?0x677886:tile<6?0xa9b8bf:0x899aa7;
                yield shade(base,g-138);
            }
            case "su_24m" -> neutral?shade(0x92a2af,(g-158)*11/10):c;
            case "su_24m_ua" -> range<28&&g>74&&g<230?shade(0xa6b2b9,(g-176)*9/10):c;
            case "rafale_c" -> neutral?shade(0x949eaa,(g-168)*11/10):c;
            case "f16c" -> neutral?shade(0x788693,(g-126)*11/10):c;
            case "f22" -> neutral?shade(0x808d99,(g-126)*9/10):c;
            default -> c;
        };
    }
    static void airframe(ZipFile jar,String id,boolean cabin)throws IOException{
        String file=(cabin?"cockpit/":"bedrock/vehicle/")+id;
        var image=source(jar,file);
        for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){
            int c=image.getRGB(x,y);
            if((c>>>24)==0)continue;
            int a=c>>>24, r=c>>16&255,g=c>>8&255,b=c&255;
            int finish=paint(id,c,x,y);
            if(!cabin&&id.equals("su_34")&&r==27&&g==28&&b==27)finish=0x343e49;
            if(cabin){
                // Cabin UVs often borrow the paint sheet of a different aircraft.
                // Keep luminous colours and raise contrast on neutral panel edges only.
                finish=c;
                if(Math.abs(r-g)<12&&Math.abs(g-b)<14&&g>21&&g<192)
                    finish=shade(0x5d6772,(g-105)*11/10);
            }
            image.setRGB(x,y,(a<<24)|(finish&0xffffff));
        }
        if(!cabin&&id.equals("mig_29_ua")){
            // Shared tail and wing decal cell, centred at (958.5,135.5).
            for(int y=125;y<146;y++)for(int x=948;x<969;x++){
                int d=(x-958)*(x-958)+(y-135)*(y-135);
                image.setRGB(x,y,d<=30?0xff285f97:d<=90?0xffebc34d:0);
            }
        }
        if(!cabin&&id.equals("su_30")){
            // Mirrored dorsal panels; point both insignia towards the nose.
            for(int x0:new int[]{134,114}){
                int y0=x0==134?60:174;
                for(int j=-7;j<=7;j++)for(int i=-7;i<=7;i++){
                    double angle=Math.atan2(j,i)+.35;
                    double radius=Math.hypot(i,j);
                    double d=radius*Math.cos(Math.abs(Math.IEEEremainder(angle,Math.PI*.4))-Math.PI*.4);
                    if(d<2.1)image.setRGB(x0+i,y0+j,d<1.53?0xff993941:0xffe6e5df);
                }
            }
        }
        guard(image);
        save(image,file);
    }

    static void rect(Graphics2D g,int c,int x,int y,int w,int h){
        g.setColor(new Color(c));g.fillRect(x,y,w,h);
    }
    static void pylon()throws IOException{
        var im=new BufferedImage(64,32,BufferedImage.TYPE_INT_RGB);
        var g=im.createGraphics();
        rect(g,0xe9ebee,0,0,64,32);
        rect(g,0xfafafa,0,0,64,2);
        rect(g,0xd1d4d7,0,12,64,4);
        rect(g,0xb6bbc1,0,14,64,2);
        rect(g,0xf9fafb,0,19,64,2);
        rect(g,0xced0d2,0,28,64,3);
        rect(g,0xadb4bd,18,3,14,9);
        rect(g,0xf9fafa,19,4,12,7);
        rect(g,0xdde1e6,19,5,12,6);
        for(int x:new int[]{20,29})for(int y:new int[]{5,9})rect(g,0x848895,x,y,1,1);
        for(int x:new int[]{6,12,39,55,60})rect(g,0x9ca3ac,x,3,1,1);
        rect(g,0x6a7078,43,6,8,3);
        rect(g,0xeff3f5,44,7,3,1);
        g.dispose();
        save(im,"pylon");
    }

    // Three-pixel workshop lettering. Each side is packed in its own UV orientation.
    static final String FONT="0123456789-ХМADGERTMCXI";
    static final String[] ROWS={"75557","26227","71747","71717","55711","74717","74757","71122","75757","75717","00700","55255","57755","25755","65556","34453","74647","65655","72222","57755","74447","55255","72227"};
    static void stencil(Graphics2D g,String text,int x,int y,boolean flip){
        for(int i=0;i<text.length();i++){
            String glyph=ROWS[FONT.indexOf(text.charAt(i))];
            for(int row=0;row<5;row++)for(int col=0;col<3;col++)
                if(((glyph.charAt(row)-'0')&(4>>col))!=0)
                    rect(g,0x263e55,x+(flip?text.length()*4-2-i*4-col:i*4+col),y+row,1,1);
        }
    }
    static void store(ZipFile jar,String id)throws IOException{
        String file="bedrock/projectile/"+id;
        var im=source(jar,file);
        var g=im.createGraphics();
        boolean kh=Set.of("kh59m","kh25","kh29","kh31","agm65").contains(id);
        if(kh){
            String name=switch(id){
                case "kh25"->"Х-25";case "kh29"->"Х-29";case "kh31"->"Х-31";
                case "agm65"->"AGM-65";default->"Х-59М";
            };
            int base=switch(id){
                case "kh25"->0xb9c3c6;case "kh29"->0xd2d8d6;case "kh31"->0xb4c2c9;
                case "agm65"->0xa8afa0;default->0xc3d0d5;
            };
            for(int y:new int[]{2,38}){
                for(int row=0;row<16;row++)
                    rect(g,shade(base,row<2?13:row<10?0:row<14?-9:-19),2,y+row,96,1);
                for(int x:new int[]{16,71,91}){
                    rect(g,shade(base,-20),x,y,1,16);rect(g,shade(base,10),x+1,y,1,16);
                }
                stencil(g,name,32,y+5,y==2);
                rect(g,shade(base,-34),80,y+6,5,2);
            }
            // Do not transpose the stencil onto the top of the missile.
            rect(g,base,104,2,16,96);
            for(int y:new int[]{16,71,91})rect(g,shade(base,-20),104,y,16,1);
            for(int x:new int[]{2,36})for(int y=58;y<74;y++)for(int u=x;u<x+(x==2?30:20);u++){
                int c=im.getRGB(u,y);
                if(c>>>24!=0)im.setRGB(u,y,shade(base,(c>>8&255)-208));
            }
        }
        if(id.equals("mica_em")){
            for(int y:new int[]{2,38}){
                int x=y==2?33:13;
                rect(g,0xe1e6e9,x-1,y+2,9,7);
                stencil(g,"EM",x,y+3,y==38);
            }
        }
        // Keep the fin roots free of lettering. The small variant tabs sit
        // ahead of the long fins, where the model exposes both sides.
        int tab=switch(id){
            case "r27er" -> 0x345672;
            case "r27et" -> 0xb2773e;
            case "r771" -> 0x35546a;
            case "aim9x" -> 0x456279;
            case "aim120d" -> 0x547683;
            default -> 0;
        };
        if(tab!=0)for(int y:new int[]{2,38}){
            rect(g,tab,26,y+5,6,3);
            rect(g,0xe5e8e4,28,y+6,3,1);
        }
        if(!kh&&!id.equals("kh69")){
            for(int y=0;y<im.getHeight();y++)for(int x=0;x<im.getWidth();x++){
                int c=im.getRGB(x,y);
                if((c>>>24)==0)continue;
                int r=c>>16&255,b=c&255;
                if(r>105&&Math.abs(b-r)<32){
                    int steel=shade(0xb7c5cf,(c>>8&255)-193);
                    im.setRGB(x,y,(c&0xff000000)|mix(c,steel,28));
                }
            }
        }
        g.dispose();
        guard(im);
        save(im,file);
    }

    public static void main(String[] args)throws Exception{
        ImageIO.setUseCache(false);
        try(var jar=new ZipFile("FlightBlocks-Standalone-0.13.8.jar")){
            pylon();
            for(String id:PLANES){
                // These three exterior sheets are generated at native resolution by FleetPaint.
                if(!id.startsWith("su_24m")&&!id.equals("rafale_c"))airframe(jar,id,false);
                airframe(jar,id,true);
            }
            try(var files=Files.list(OUT.resolve("bedrock/projectile"))){
                for(Path p:files.toList())store(jar,p.getFileName().toString().replace(".png",""));
            }
        }
    }
}
