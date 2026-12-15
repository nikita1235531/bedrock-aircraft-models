import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

// A continuous tint with a soft reflection across the curved crown.
class CanopyTint {
    public static void main(String[] args) throws Exception {
        var image=new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<128;y++)for(int x=0;x<128;x++){
            double side=Math.abs((x-63.5)/64);
            int glow=(int)(28*(1-side)+32*Math.exp(-Math.pow((side-.42-.04*y/128)/.085,2)));
            image.setRGB(x,y,0x35617a+glow*0x010101);
        }
        ImageIO.write(image,"png",new File("resources/assets/flightblocks/textures/bedrock/canopy.png"));
    }
}
