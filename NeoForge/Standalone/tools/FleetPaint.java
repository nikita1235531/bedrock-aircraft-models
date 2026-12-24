import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.util.Random;

/** Original 80 texels/block paint sheets. Top and side projections share the longitudinal datum. */
public class FleetPaint {
    static int tint(int rgb,int delta){
        int out=0;
        for(int i=0;i<24;i+=8)out|=Math.clamp(((rgb>>i)&255)+delta,0,255)<<i;
        return out;
    }
    static void sheet(String model,boolean rafale,boolean ua)throws Exception{
        BufferedImage image=new BufferedImage(2048,2048,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=image.createGraphics();
        Random random=new Random(47101);
        int color=rafale?0xadadaf:ua?0xc1c0bb:0x9ca1a6;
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
                g.setColor(random.nextBoolean()?new Color(15,21,32,12):new Color(255,255,255,13));
                g.fillRect(x,y,w,h);
                g.setColor(new Color(44,50,59,80));g.drawLine(x,y,x+w,y);g.drawLine(x,y,x,y+h);
                g.setColor(new Color(255,255,255,47));g.drawLine(x+1,y+1,x+w-1,y+1);
                g.setColor(new Color(42,49,59,78));
                for(int k=5;k<w-2;k+=9)g.fillRect(x+k,y+3,2,1);
                if(random.nextInt(7)==0){
                    g.drawRect(x+12,y+9,29,15);
                    g.fillRect(x+14,y+11,2,2);g.fillRect(x+37,y+20,2,2);
                    if(random.nextBoolean()){
                        g.setColor(new Color(207,163,74));g.fillRect(x+16,y+18,11,2);
                        g.setColor(new Color(69,72,78));g.fillRect(x+16,y+13,18,3);
                    }
                }
                x+=w;
            }
            y+=h;
        }
        for(int k=0;k<48000;k++){
            int x=random.nextInt(1840),y=random.nextInt(2048);
            int c=tint(image.getRGB(x,y),random.nextInt(21)-10);
            g.setColor(new Color(c));g.fillRect(x,y,2,2);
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
        g.dispose();
        ImageIO.write(image,"png",new File("resources/assets/flightblocks/textures/bedrock/vehicle/"+model+".png"));
    }
    public static void main(String[] args)throws Exception{
        sheet("rafale_c",true,false);sheet("su_24m",false,false);sheet("su_24m_ua",false,true);
    }
}
