import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

// A 32-cell pixel grid on the existing canopy UVs. Keep the centre clear.
class CanopyTint {
    private static int glass(int x,int y) {
        int edge=Math.min(x,31-x);
        if(edge==0 || y==0 || y==31)return 0x203e53;
        if(edge==1)return 0x426e85;
        int band=edge+(y<9?1:y>24?-1:0);
        int color=band<5?0x2a526c:band<9?0x386682:band<12?0x52859e:0x6799ac;
        // Stepped reflection along the shoulder, broken near the frames.
        int line=9+(y+2)/8;
        if(edge==line && y>2 && y<28 && y!=10 && y!=11)color=0x8dbdce;
        if(edge==line+1 && (y<8 || y>=16 && y<21))color=0x78a9c1;
        if(y>=3 && y<=7 && edge==y+1)return 0xc3e6ee;
        if(y>=4 && y<=5 && edge==y-1)return 0x82b4cd;
        if(y>=13 && y<=17 && edge==y-10)return 0xd4f1f5;
        if(y>=15 && y<=16 && edge==y-10+2)return 0x98cbdc;
        if(y>=22 && y<=24 && edge==y-17)return 0xa2d3e2;
        return color;
    }
    public static void main(String[] args) throws Exception {
        var image=new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<128;y++)for(int x=0;x<128;x++)
            image.setRGB(x,y,glass(x/4,y/4));
        ImageIO.write(image,"png",new File("resources/assets/flightblocks/textures/bedrock/canopy.png"));
    }
}
