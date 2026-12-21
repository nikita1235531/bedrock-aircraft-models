package flightblocks;
final class MapPixels {
    static double shade(boolean flat,int y,int previousY){
        if(flat || previousY==Integer.MIN_VALUE)return .62;
        return .62+Math.clamp(y-previousY,-3,3)*.06;
    }
    static String row(double z,double step){
        return String.valueOf((char)('A'+Math.floorMod((int)Math.floor(z/step),26)));
    }
    static String column(double x,double step){
        return Integer.toString(1+Math.floorMod((int)Math.floor(x/step),26));
    }
    static int world(double pixel,int width,double center,double radius){
        return (int)Math.floor(center+(2*pixel/width-1)*radius);
    }
}
