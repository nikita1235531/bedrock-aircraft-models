import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Generate the original pixel art and a tileable opacity field for the wing shaders. */
class FlightArt {
    static void save(BufferedImage image,String name)throws Exception {
        ImageIO.write(image,"PNG",new File("resources/assets/flightblocks/textures/"+name+".png"));
    }
    static void box(Graphics2D g,int c,int x,int y,int w,int h){
        g.setColor(new Color(c)); g.fillRect(x,y,w,h);
    }
    static BufferedImage icon(){
        var i=new BufferedImage(80,24,BufferedImage.TYPE_INT_ARGB);
        var g=i.createGraphics();
        for(int side:new int[]{-1,1}){
            for(int j=0;j<6;j++)box(g,0x69757b,54+j,11+side*(j+3),21-j,2);
            box(g,0x6a7074,12,11+side*6,4,2);
        }
        for(int n=0;n<5;n++)box(g,0x434d56,2+n*3,11-n,5,2*n+1);
        box(g,0x616d77,14,7,64,10);box(g,0x818e94,18,6,34,11);
        box(g,0xbec9cb,18,6,34,3);box(g,0xabb9bf,14,7,63,1);
        for(int x:new int[]{30,51})box(g,0x505c65,x,6,1,11);
        box(g,0x38414a,36,11,10,1);
        g.dispose();return i;
    }
    public static void main(String[] args)throws Exception{
        var atlas=new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB);
        var g=atlas.createGraphics();
        box(g,0xffffff,0,0,128,128);
        int[] shades={0xc6ced0,0xb6bfc2,0xa7b0b4,0x9aa5a9,0x929da2,0x899498,0x7d898e};
        for(int j=0;j<7;j++)box(g,shades[j],0,j*8,128,8);
        box(g,0x525a60,0,0,21,56);box(g,0x727d82,0,8,21,9);
        for(int x:new int[]{21,26,50,53,82,92,120}){
            box(g,0x637075,x,4,1,48);box(g,0xc0cace,x+1,7,1,39);
            for(int y=9;y<50;y+=8)box(g,0x4e5659,x+3,y,1,1);
        }
        box(g,0x525e65,33,24,7,6);box(g,0xbdc7cb,34,25,5,4);
        box(g,0x495459,58,24,18,1);
        for(int x=58;x<77;x+=3)box(g,0x43494e,x,27,2,2+x%2);
        box(g,0xacb8be,0,64,128,64);
        box(g,0xd7e0e4,0,69,128,3);box(g,0x95a3ac,98,64,2,64);
        box(g,0x839198,0,116,128,10);
        g.dispose();save(atlas,"bedrock/projectile/kab500");
        var icon=icon();
        var tile=new BufferedImage(96,96,BufferedImage.TYPE_INT_ARGB);
        g=tile.createGraphics();g.rotate(-Math.PI/4,48,48);g.drawImage(icon,0,34,96,28,null);g.dispose();
        save(tile,"item/kab500");
        tile=new BufferedImage(300,64,BufferedImage.TYPE_INT_ARGB);
        g=tile.createGraphics();g.drawImage(icon,27,9,160,48,null);g.dispose();
        save(tile,"overlay/kab500");
        var cloud=new BufferedImage(256,128,BufferedImage.TYPE_INT_ARGB);
        var rng=new java.util.Random(719);
        double[][] field=new double[128][256];
        for(int step=32;step>=2;step/=2){
            int w=256/step,h=128/step;
            double[][] grid=new double[h][w];
            for(double[] row:grid)for(int j=0;j<w;j++)row[j]=rng.nextDouble()-.5;
            for(int y=0;y<128;y++)for(int x=0;x<256;x++){
                int a=x/step,b=y/step,c=(a+1)%w,d=(b+1)%h;
                double u=smooth((x%step)/(double)step),v=smooth((y%step)/(double)step);
                field[y][x]+=Math.sqrt(step)*((1-v)*(grid[b][a]*(1-u)+grid[b][c]*u)
                    +v*(grid[d][a]*(1-u)+grid[d][c]*u));
            }
        }
        for(int y=0;y<128;y++)for(int x=0;x<256;x++){
            int alpha=Math.clamp(Math.round(164+29*field[y][x]),32,255);
            cloud.setRGB(x,y,alpha<<24|0xffffff);
        }
        save(cloud,"wing_mist");
    }
    static double smooth(double u){return u*u*(3-2*u);}
}
