import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.zip.*;
import javax.imageio.ImageIO;

/** Bake high-density markings into vacant UV space. Run on the 0.9.18 source assets. */
class Insignia {
    static final Path ROOT=Path.of("resources/assets/flightblocks");
    static final int SIZE=1028, RED=0xba2533, WHITE=0xf2f5ee;
    static final String BASE="a0adea3";
    record Patch(int x,int y,int w,int h,int u,int v,int scale,int cx,int cy,int rx,int ry) {
        double X(double a){return u+scale*(a-x);}
        double Y(double a){return v+scale*(a-y);}
        Rectangle dest(){return new Rectangle(u,v,w*scale,h*scale);}
    }
    static byte[] source(Path path)throws Exception{
        var process=new ProcessBuilder("git","show",BASE+":NeoForge/Standalone/"+path)
            .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        byte[] data=process.getInputStream().readAllBytes();
        if(process.waitFor()!=0)throw new IOException(path.toString());
        return data;
    }
    final ArrayList<Patch> patches=new ArrayList<>();
    final boolean ua;
    final BufferedImage img;
    final Graphics2D g;
    static void color(Graphics2D g,int c){g.setColor(new Color(c));}
    static void star(Graphics2D g,int c,double r){
        var path=new Path2D.Double();
        for(int i=0;i<10;i++){
            double a=Math.PI*i/5,d=i%2==0?r:.398*r,x=d*Math.sin(a),y=-d*Math.cos(a);
            if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
        }
        path.closePath();color(g,c);g.fill(path);
    }
    static void disk(Graphics2D g,int c,double r){
        color(g,c);g.fill(new Ellipse2D.Double(-r,-r,r*2,r*2));
    }
    Graphics2D patch(Patch p){
        for(var other:patches)if(other.dest().intersects(p.dest()))throw new IllegalArgumentException(p.toString());
        patches.add(p);
        var sub=(Graphics2D)g.create();
        sub.clip(p.dest());
        sub.setComposite(AlphaComposite.Src);
        sub.translate(p.u,p.v);sub.scale(p.scale,p.scale);sub.translate(-p.x,-p.y);
        sub.drawImage(img.getSubimage(p.x,p.y,p.w,p.h),p.x,p.y,null);
        sub.setComposite(AlphaComposite.SrcOver);
        sub.translate(p.cx,p.cy);
        return sub;
    }
    // Clear just the old stencil ink, keeping panel seams and alpha cutouts.
    void erase(Patch p,boolean alpha){
        for(int y=p.cy-p.ry;y<p.cy+p.ry;y++)for(int x=p.cx-p.rx;x<p.cx+p.rx;x++){
            int old=img.getRGB(x,y),r=(old>>16)&255,b=old&255;
            boolean darkPaint=p.cx==418||p.cx==118||p.cx==202&&p.cy==26;
            if(!alpha&&!darkPaint&&!(r>b+28||r>220||b>r+85))continue;
            if(darkPaint&&r<82&&r<b)continue;
            int value=alpha?0:img.getRGB(x<p.cx?p.cx-p.rx:p.cx+p.rx,y);
            for(int j=0;j<p.scale;j++)for(int i=0;i<p.scale;i++)
                img.setRGB((int)p.X(x)+i,(int)p.Y(y)+j,value);
        }
    }
    void badge(Patch p,double a,double shear,double b){
        var pen=patch(p);erase(p,false);
        pen.transform(new AffineTransform(a,shear,0,b,0,0));
        if(ua){disk(pen,0x1958ad,1);disk(pen,0xffd340,.58);}
        else{star(pen,WHITE,.98);star(pen,RED,.77);}
        pen.dispose();
    }
    static void number(Graphics2D pen,String digits,double w,double h,int c,int border){
        var ink=new Area();
        int i=0;
        for(char d:digits.toCharArray()){
            String bits=switch(d){
                case '0'->"111101101101111";
                case '1'->"010110010010111";
                case '2'->"111001111100111";
                case '5'->"111100111001111";
                case '7'->"111001010010010";
                case '8'->"111101111101111";
                default->throw new IllegalArgumentException();
            };
            for(int k=0;k<15;k++)if(bits.charAt(k)=='1')
                ink.add(new Area(new Rectangle2D.Double((i+k%3-3.5)*w/7,(k/3-2.5)*h/5,w/7+.001,h/5+.001)));
            i+=4;
        }
        color(pen,border);pen.setStroke(new BasicStroke((float)(w*.09)));pen.draw(ink);
        color(pen,c);pen.fill(ink);
    }
    void code(Patch p,String s,double w,double h,boolean flip){
        var pen=patch(p);erase(p,false);
        if(flip)pen.scale(-1,1);
        boolean white=s.equals("18");
        number(pen,s,w,h,white?WHITE:RED,white?0x566270:WHITE);
        pen.dispose();
    }
    void mesh(String name)throws Exception{
        Path file=ROOT.resolve("aircraft/"+name+".mesh");
        int[] counts=new int[patches.size()];
        var bytes=new ByteArrayOutputStream();
        try(var in=new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(source(file))));
            var out=new DataOutputStream(new GZIPOutputStream(bytes))){
            int n=in.readInt();out.writeInt(n);
            for(int i=0;i<n;i++){
                out.writeUTF(in.readUTF());out.writeUTF(in.readUTF());
                for(int k=0;k<3;k++)out.writeFloat(in.readFloat());
                int mat=in.readInt(),count=in.readInt();out.writeInt(mat);out.writeInt(count);
                float[] face=new float[36];
                for(int j=0;j<count;j+=4){
                    for(int k=0;k<36;k++)face[k]=in.readFloat();
                    if(mat==0){
                        double x=SIZE,y=SIZE,r=0,b=0;
                        for(int k=3;k<36;k+=9){
                            double u=face[k]*SIZE,v=face[k+1]*SIZE;
                            x=Math.min(x,u);y=Math.min(y,v);r=Math.max(r,u);b=Math.max(b,v);
                        }
                        for(int l=0;l<patches.size();l++){
                            Patch p=patches.get(l);
                            if(p.dest().intersects(x,y,r-x+.01,b-y+.01))
                                throw new IOException("Occupied "+p);
                            if(r<=p.cx-p.rx||x>=p.cx+p.rx||b<=p.cy-p.ry||y>=p.cy+p.ry)continue;
                            if(x<p.x||y<p.y||r>p.x+p.w||b>p.y+p.h)
                                throw new IOException(p+" needs "+x+" "+y+" "+r+" "+b);
                            counts[l]++;
                            for(int k=3;k<36;k+=9){
                                face[k]=(float)(p.X(face[k]*SIZE)/SIZE);
                                face[k+1]=(float)(p.Y(face[k+1]*SIZE)/SIZE);
                            }
                            break;
                        }
                    }
                    for(float v:face)out.writeFloat(v);
                }
            }
        }
        for(int n:counts)if(n==0)throw new IOException("Empty marking in "+name);
        System.out.println(name+" "+java.util.Arrays.toString(counts));
        Files.write(file,bytes.toByteArray());
    }
    void rafale(int x,int y,boolean fin){
        var pen=(Graphics2D)g.create();
        pen.translate(x,y);pen.scale(fin?22:34,fin?46:34);
        disk(pen,0xe6be6e,1);disk(pen,0xc5293c,.88);disk(pen,WHITE,.65);disk(pen,0x22457b,.38);
        pen.dispose();
    }
    void emblem(int x,int y,boolean naval){
        var pen=(Graphics2D)g.create();pen.translate(x,y);
        if(naval){star(pen,WHITE,19);star(pen,RED,15);}
        else{
            disk(pen,0xf5ebd6,16);disk(pen,0x252b37,14);
            color(pen,0xf5ebd6);
            pen.fillPolygon(new int[]{-11,-5,0,5,11,0},new int[]{-4,-4,1,-4,-4,7},6);
        }
        pen.dispose();
    }
    // Retain original typefaces and the reversed stencil on mirrored UV islands.
    void sharpen(int x,int y,int width,int height){
        var pixels=img.getRGB(x-1,y-1,width+2,height+2,null,0,width+2);
        for(int v=0;v<height;v++)for(int u=0;u<width;u++){
            int i=(v+1)*(width+2)+u+1,c=pixels[i],changed=c&0xff000000;
            for(int shift=0;shift<=16;shift+=8){
                int value=(c>>shift)&255;
                int mean=0;
                for(int offset:new int[]{-1,1,-width-2,width+2})mean+=(pixels[i+offset]>>shift)&255;
                int diff=value-mean/4;
                changed|=Math.clamp(value+(Math.abs(diff)<8?0:Math.clamp(diff,-36,36)),0,255)<<shift;
            }
            img.setRGB(x+u,y+v,changed);
        }
    }
    Insignia(String name)throws Exception{
        Path file=ROOT.resolve("textures/bedrock/vehicle/"+name+".png");
        img=ImageIO.read(new ByteArrayInputStream(source(file)));
        g=img.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        ua=name.endsWith("_ua");
        switch(name){
            case "mig_29","mig_29_ua"->{
                badge(new Patch(32,174,38,32,243,501,3,54,189,10,10),9,-4,8.5);
                badge(new Patch(758,294,39,39,106,502,3,780,315,10,12),9.5,-6,9.3);
                for(int i=0;i<4;i++){
                    int x=(i<2?947:179)+64*(i%2),y=i<2?192:408;
                    badge(new Patch(x-15,y-17,31,32,362+i*96,501,3,x,y,8,8),7.3,i%2==0?3.2:2.1,6.6);
                }
                code(new Patch(0,63,70,12,108,105,3,15,69,6,3),"51",9,5,false);
                code(new Patch(690,45,75,12,330,105,3,747,51,6,3),"51",9,5,false);
            }
            case "su_24m","su_24m_ua"->{
                badge(new Patch(182,136,46,28,12,310,4,202,149,9,10),8,-4,8.5);
                badge(new Patch(577,179,60,54,210,310,4,605,207,14,14),12.8,9.5,9.1);
                code(new Patch(240,50,86,12,465,310,5,306,56,6,3),"18",9,5,false);
                code(new Patch(565,50,87,12,465,380,5,586,56,6,3),"18",9,5,false);
            }
            case "su_34"->{
                badge(new Patch(383,330,80,150,520,612,2,418,385,10,18),10,0,18);
                code(new Patch(87,240,78,60,528,314,2,118,264,9,10),"05",14,15,false);
                code(new Patch(171,5,79,44,556,480,2,202,26,9,10),"05",14,15,true);
            }
            case "su_30"->{
                code(new Patch(667,201,30,26,62,354,3,685,214,4,7),"27",6,11,false);
                code(new Patch(663,306,30,26,159,354,3,677,320,4,7),"27",6,11,true);
                emblem(184,242,false);emblem(396,242,false);
            }
            case "su_33"->{
                var p=new Patch(945,436,26,30,90,355,4,956,452,6,9);
                var pen=patch(p);erase(p,true);
                pen.scale(.6,1);star(pen,WHITE,9);star(pen,RED,7);pen.dispose();
                emblem(184,242,true);
            }
            case "rafale_c"->{sharpen(625,423,352,54);sharpen(394,159,112,65);rafale(307,781,false);rafale(673,532,true);rafale(930,532,true);}
            case "f22"->{
                sharpen(722,184,85,118);
                color(g,0xbec5ce);g.fillRect(350,594,79,15);
                color(g,0x48515d);g.fillRect(352,596,75,11);
                color(g,0xbec5ce);g.fillRect(352,600,75,3);
                g.translate(389,601);disk(g,0xbec5ce,18);disk(g,0x414d5c,16);star(g,0xd3d9dd,15);
            }
            case "f16c"->{
                sharpen(617,568,296,105);sharpen(688,871,107,70);
                for(int x:new int[]{601,788}){
                    color(g,0x202c38);g.fillRect(x,526,143,31);
                    color(g,0xffbc47);g.fillRect(x,557,143,7);
                    color(g,WHITE);g.setFont(new Font(Font.MONOSPACED,Font.BOLD,12));
                    g.drawString("FALCON",x==601?661:828,547);
                }
                color(g,0xffbe4b);g.fillRect(798,884,122,36);
                color(g,0x132331);g.setFont(new Font(Font.MONOSPACED,Font.BOLD,21));g.drawString("RESCUE",821,909);
            }
        }
        if(!patches.isEmpty()&&!ua)mesh(name);
        g.dispose();ImageIO.write(img,"PNG",file.toFile());
    }
    public static void main(String[] args)throws Exception{
        for(String id:"mig_29 mig_29_ua su_24m su_24m_ua su_34 su_30 su_33 rafale_c f22 f16c".split(" "))new Insignia(id);
    }
}
