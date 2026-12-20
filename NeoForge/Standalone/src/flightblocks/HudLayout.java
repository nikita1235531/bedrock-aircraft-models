package flightblocks;

/** Positions in scaled GUI pixels. Keep the centre free even at 320 x 240. */
record HudLayout(int side,int cell,int slots,int width,int height) {
    static HudLayout of(int w,int h,int n){
        int side=Math.clamp(Math.min(h/4,w/5),60,106);
        int cell=Math.min(62,(w-2*(side+13))/n);
        return new HudLayout(side,cell,n,w,h);
    }
    int mapX(){return width-side-7;}
    int mapY(){return height-side-7;}
    int stripX(){return (width-cell*slots)/2;}
    int stripY(){return height-36;}
    static int pixel(double offset,int side,int radius){
        return (int)Math.round(offset*side/(2.0*radius));
    }
}
