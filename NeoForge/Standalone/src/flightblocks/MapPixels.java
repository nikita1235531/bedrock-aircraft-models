package flightblocks;
final class MapPixels {
    static int world(double pixel,int width,double center,double radius){
        return (int)Math.floor(center+(2*pixel/width-1)*radius);
    }
}
