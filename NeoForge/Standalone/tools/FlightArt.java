import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Generate a tileable opacity field for the wing shaders. */
class FlightArt {
    static void save(BufferedImage image,String name)throws Exception {
        ImageIO.write(image,"PNG",new File("resources/assets/flightblocks/textures/"+name+".png"));
    }
    public static void main(String[] args)throws Exception{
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
