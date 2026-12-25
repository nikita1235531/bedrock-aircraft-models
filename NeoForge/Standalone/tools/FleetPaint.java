import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.util.Random;

/** 40 texels/block paint sheets. Top and side projections share the longitudinal datum. */
public class FleetPaint {
    static int tint(int rgb,int delta){
        int out=0;
        for(int i=0;i<24;i+=8)out|=Math.clamp(((rgb>>i)&255)+delta,0,255)<<i;
        return out;
    }
    static void sheet(String model,boolean rafale,boolean ua)throws Exception{
        BufferedImage image=new BufferedImage(1024,1024,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        // Layout coordinates are half-texels. Draw at native output resolution.
        g.scale(.5,.5);
        g.setStroke(new BasicStroke(2));
        Random random=new Random(47101);
        int color=rafale?0x8995a2:ua?0xa6b2b9:0x92a2af;
        g.setColor(new Color(color));g.fillRect(0,0,2048,2048);
        if(ua){
            int[] tones={0xdcdad0,0x93908a,0x666967,0x777873,0xcac9be,0xabadab};
            for(int j=0;j<390;j++){
                int x=random.nextInt(148)*12,y=random.nextInt(170)*12;
                g.setColor(new Color(tones[random.nextInt(tones.length)]));
                for(int k=0;k<7;k++){
                    g.fillRect(x,y,12*(1+random.nextInt(4)),12*(1+random.nextInt(3)));
                    x+=12*(random.nextInt(3)-1);y+=12*(random.nextInt(3)-1);
                }
            }
        }
        // Interrupted panels, fasteners, narrow service doors and stencilled warning bars.
        for(int y=0;y<2048;){
            int h=32+8*random.nextInt(6);
            for(int x=-random.nextInt(90);x<1850;){
                int w=64+8*random.nextInt(13);
                g.setColor(random.nextBoolean()?new Color(15,21,32,16):new Color(255,255,255,15));
                g.fillRect(x,y,w,h);
                g.setColor(new Color(34,46,63,94));g.drawLine(x,y,x+w,y);g.drawLine(x,y,x,y+h);
                g.setColor(new Color(255,255,255,47));g.drawLine(x+2,y+2,x+w-2,y+2);
                g.setColor(new Color(42,49,59,78));
                for(int k=5;k<w-2;k+=12)g.fillRect(x+k,y+5,2,2);
                if(random.nextInt(5)==0){
                    g.drawRect(x+12,y+9,29,15);
                    g.fillRect(x+14,y+11,2,2);g.fillRect(x+37,y+20,2,2);
                    if(random.nextBoolean()){
                        g.setColor(new Color(207,163,74));g.fillRect(x+16,y+18,11,2);
                        g.setColor(new Color(69,72,78));g.fillRect(x+16,y+13,18,3);
                    }
                }
                if(w>=96&&h>=48&&random.nextInt(9)==0){
                    g.setColor(new Color(38,51,70,95));
                    for(int k=0;k<6;k++)g.fillRect(x+w-38+k*4,y+12,2,12);
                    g.fillRect(x+w-38,y+28,22,2);
                }
                x+=w;
            }
            y+=h;
        }
        // A contrasting walkway, slat borders and inspection covers follow the wing sweep.
        for(int side:new int[]{-1,1}){
            for(int j=0;j<2;j++){
                int length=rafale?212:345;
                int u=rafale?1008:1182, v=720+side*(rafale?156:218);
                int rise=side*(rafale?184:349);
                g.setColor(new Color(39,51,66,j==0?100:64));
                g.drawLine(u+12*j,v,u+length+12*j,v+rise);
                for(int k=0;k<5;k++){
                    int x=u+10+k*length/6,y=v+k*rise/6;
                    g.fillRect(x+27*j,y,6,3);
                }
            }
            int u=rafale?987:1180, v=720+side*(rafale?123:201);
            g.setColor(new Color(52,63,77,80));
            g.drawRect(u,v-12,134,24);
            for(int j=0;j<10;j++)g.fillRect(u+6+13*j,v-6,7,12);
        }
        // Sparse raster grain keeps the smallest panels readable at inventory scale.
        for(int k=0;k<11500;k++){
            int x=random.nextInt(919),y=random.nextInt(1024);
            image.setRGB(x,y,0xff000000|tint(image.getRGB(x,y),random.nextInt(15)-7));
        }
        // Dedicated decal strip with transparency outside the insignia.
        g.setComposite(AlphaComposite.Clear);g.fillRect(1856,0,192,2048);
        g.setComposite(AlphaComposite.SrcOver);g.translate(1856,0);
        if(rafale){
            int[] inks={0xceb16a,0x9b2b34,0xe5e5dd,0x263e62};
            int[] radius={81,78,53,28};
            for(int i=0;i<4;i++){int r=radius[i];g.setColor(new Color(inks[i]));g.fillOval(96-r,96-r,2*r,2*r);}
        }else if(ua){
            g.setColor(new Color(0xe4c14c));g.fillOval(19,19,154,154);
            g.setColor(new Color(0x285e9a));g.fillOval(46,46,100,100);
        }else{
            for(int r:new int[]{93,87,81}){
                Polygon star=new Polygon();
                for(int i=0;i<10;i++){
                    double a=i*Math.PI/5,d=i%2==0?r:r*.395;
                    star.addPoint(96+(int)(d*Math.sin(a)),101-(int)(d*Math.cos(a)));
                }
                g.setColor(new Color(r==87?0xf9eee5:0xb72d34));g.fillPolygon(star);
            }
        }
        for(int i=0;i<(ua?2:3);i++){
            g.setColor(new Color((rafale?new int[]{0x243b62,0xeeeeea,0x9d2932}:ua?
                new int[]{0x2764ad,0xeecf48}:new int[]{0xeeeeee,0x446089,0xb03d40})[i]));
            if(rafale)g.fillRect(6+i*60,205,60,98);else if(ua)g.fillRect(6,205+49*i,180,49);
            else g.fillRect(6,205+33*i,180,33);
        }
        for(int i=0;i<2;i++){
            String label=rafale?(i==0?"144":"4-GU"):ua?"11":"08";
            g.setColor(new Color(rafale?0x343941:ua?0xf9cf43:0xeeeeea));
            g.setFont(new Font(Font.MONOSPACED,Font.BOLD,rafale?61:86));
            var metrics=g.getFontMetrics();
            g.drawString(label,(192-metrics.stringWidth(label))/2,407+i*128);
        }
        g.setColor(new Color(ua?0x646458:0xe2ddd0));g.fillRect(0,640,192,128);
        g.setColor(Color.WHITE);g.fillRect(0,1800,192,248);
        if(!rafale){
            g.setTransform(new java.awt.geom.AffineTransform());
            g.setStroke(new BasicStroke(1));
            // Su-24: run the seams along the swept panels in the top projection.
            for(int side:new int[]{-1,1}){
                for(int span=114;span<354;span++){
                    int y=360+side*span;
                    int lead=Math.round(553+.494f*(span-102));
                    int flap=Math.round(664+.18f*(span-102));
                    for(int x=lead;x<lead+6;x++)
                        image.setRGB(x,y,0xff000000|tint(image.getRGB(x,y),ua?9:24));
                    for(int x:new int[]{lead+6,flap-2}){
                        image.setRGB(x,y,0xff000000|tint(image.getRGB(x,y),-31));
                        if(span%5==1)image.setRGB(x+2,y,0xff000000|tint(image.getRGB(x+2,y),-27));
                    }
                }
                // Maintenance markings around the pivot access cover.
                int y=360+side*94;
                g.setColor(new Color(42,53,64,100));
                g.drawOval(552,y-9,18,18);
                g.drawOval(558,y-3,6,6);
                g.setColor(new Color(209,154,53));
                g.fillRect(566,y+side*9,6,1);
            }
        }
        if(rafale){
            // Soften the panel grid on the two delta wing skins, outside the spine.
            g.setTransform(java.awt.geom.AffineTransform.getScaleInstance(.5,.5));
            g.setColor(new Color((color & 0xffffff) | 0x96000000,true));
            for(int side:new int[]{-1,1}){
                int[] u={938,1136,1236,1296,1330,1350,1350};
                int[] v={920,1072,1150,1150,1144,938,920};
                for(int i=0;i<v.length;i++)v[i]=720+side*(v[i]-720);
                g.fillPolygon(u,v,u.length);
            }
            // Mirrored foreplanes have their own 40 px/block island away from the wing panel lines.
            g.setTransform(new java.awt.geom.AffineTransform());
            g.setStroke(new BasicStroke(1));
            g.setColor(new Color(color));
            g.fillRect(800,560,100,80);
            // Follow the swept edges; keep the centre in the fuselage base colour.
            g.setColor(new Color(tint(color,-10)));
            g.drawLine(804,570,865,625);
            g.drawLine(855,570,866,585);
            g.drawLine(865,585,886,620);
            g.drawLine(886,620,883,625);
            g.setColor(new Color(tint(color,5)));
            g.drawLine(806,570,867,625);
            g.setColor(new Color(tint(color,-17)));
            g.drawLine(810,574,856,574);
            g.drawLine(865,624,883,624);
            for(int i=814;i<855;i+=5)g.fillRect(i,576,1,1);
            // Small inspection cover and countersunk fasteners.
            g.setColor(new Color(tint(color,-12)));
            g.drawRect(836,585,7,3);
            g.setColor(new Color(tint(color,14)));
            g.fillRect(837,586,2,1);
            g.fillRect(842,586,1,1);
            g.setColor(new Color(0xc5cbd0));
            g.fillRect(839,586,2,2);
            // The fixed fairing uses a separate strip just outside the moving surface.
            g.setColor(new Color(tint(color,-7)));
            g.drawLine(901,574,909,574);
            g.drawLine(901,610,909,610);
            g.setColor(new Color(tint(color,6)));
            g.drawLine(901,575,909,575);
            g.setColor(new Color(0x505963));
            g.fillRect(893,568,5,6);
        }
        g.dispose();
        ImageIO.write(image,"png",new File("resources/assets/flightblocks/textures/bedrock/vehicle/"+model+".png"));
    }
    public static void main(String[] args)throws Exception{
        sheet("rafale_c",true,false);sheet("su_24m",false,false);sheet("su_24m_ua",false,true);
    }
}
