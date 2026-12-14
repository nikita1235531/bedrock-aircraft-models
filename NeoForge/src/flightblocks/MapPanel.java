package flightblocks;

/** Pixel offsets shared by the map, the preview and list hit testing. */
record MapPanel(int card, int rows) {
    static final int ROW = 26;
    static MapPanel layout(int side, int width, boolean showCard) {
        int wanted = 16 + Math.round((width-8)*138f/384);
        int height = showCard && side >= wanted+20+2*ROW ? wanted : 0;
        return new MapPanel(height, Math.max(1,(side-height-20)/ROW));
    }
    int start() { return card+20; }
    int row(double offset) {
        if (offset<start() || offset>=start()+rows*ROW) return -1;
        return (int)(offset-start())/ROW;
    }
    // Scale both coordinates together so off-screen icons do not pile up in the corners.
    static double edgeScale(double dx,double dz,double radius) {
        double largest=Math.max(Math.abs(dx),Math.abs(dz));
        return largest>radius ? radius/largest : 1;
    }

    static int sprite(float frame) {
        return Math.clamp(Math.round((frame-40)*.5f),0,15);
    }
}
