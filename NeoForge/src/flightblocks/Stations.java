package flightblocks;

/** Local page assignments, independent for the two seats. */
enum Stations {
    MIG("MiG-29",0,1,2,4),
    FLANKER("Su-33",3,0,7,2),
    PILOT("Su-24M",3,5,7,1),
    NAV("Su-24M",5,0,6,4);

    static final int PAGES=8;
    final String type;
    private final int[] defaults;
    private final int[] pages;
    Stations(String type,int... defaults){
        this.type=type;
        this.defaults=defaults;
        pages=defaults.clone();
    }
    void reset(){System.arraycopy(defaults,0,pages,0,4);}
    int page(int i){return pages[i];}
    void cycle(int i,int dir){pages[i]=Math.floorMod(pages[i]+dir,PAGES);}
    record Data(int damage,int faults,int heading,int course,int distance,int first,int second,int third,int active){}
    static int heading(double degrees){return Math.floorMod((int)Math.round(degrees),360);}
    static int bearing(double dx,double dz){return heading(Math.toDegrees(Math.atan2(dx,-dz)));}
}
