package fbc;

import static java.lang.Math.*;

/** All coordinates are absolute. No mutable random stream or neighbouring chunk reads. */
final class Terrain {
    static final int SIZE=16384, MINE=-3900, CITY=4500, LEVEL=96, WATER=74;
    static final int SPACING=4200, FIRST=1408, LAST=3648;
    static final int MEADOW=0, FOREST=1, WHEAT=2, SOIL=3, PASTURE=4, STONE=5, SAND=6,
        RIVER=7, ROAD=8, STRIPE=9, SHOULDER=10, HEDGE=11;
    record Land(int y,int cover,int lane,boolean bridge,boolean clear) {}
    static int hash(int x,int z){
        int n=(x*0x1f1f1f1f)^(z*0x65fe82ab)^0x789bac34;
        n=(n^(n>>>16))*0x7feb352d;
        n=(n^(n>>>15))*0x846ca68b;
        return (n^(n>>>16)) & 0x7fffffff;
    }
    static double blend(double a,double b,double t){return a+(b-a)*t;}
    static double ease(double t){t=min(1,max(0,t));return t*t*(3-2*t);}
    static double noise(double x,double z,double scale){
        double u=x/scale,v=z/scale;
        int i=(int)floor(u),j=(int)floor(v);
        double a=ease(u-i),b=ease(v-j);
        return blend(blend(hash(i,j),hash(i+1,j),a),blend(hash(i,j+1),hash(i+1,j+1),a),b)/1073741824.-1;
    }
    static double bell(double v){return exp(-v*v);}
    // The gates are equally far from the centre bridge. The runway is east of each gate.
    static int baseX(int t){return (t==0?-1500:1500)-37;}
    static int gateZ(int t){return t==0?72:-54;}
    static int baseZ(int t){
        int gate=t==0?FIRST-796:LAST+796;
        return gate-gateZ(t);
    }
    static int cityRoad(int x){
        double bend=ease((750-abs(x-baseX(1)-64))/680.);
        return CITY+(int)round((baseZ(1)+520-CITY)*bend);
    }
    static int highway(int x){
        return -65+(int)round(1100*ease((3800-abs(x))/2470.0));
    }
    static int backRoad(int x){
        return -165+(int)round(62*ease(abs(x)/600.0)*sin(x*.004));
    }
    static int channel(int x){
        return 2470+(int)round(240*sin(.00086*x)+123*sin(.0021*x)+51*noise(x,341,190));
    }
    static int crossing(int x){return abs(x)<SPACING/2?0:x<0?-SPACING:SPACING;}
    static int arch(int z){
        int p=floorMod(z-FIRST,112);
        return 4+(int)round(18*(1-pow((p-56)/56.,2)));
    }
    static boolean pier(int z){return abs(floorMod(z-FIRST+56,112)-56)<=2;}
    static Land at(int x,int z){
        int ax=abs(x),az=abs(z), lane=x-crossing(x);
        int t=x<0?0:1,dx=x-baseX(t),dz=z-baseZ(t);
        int base=max(abs(dx)-105,abs(dz)-89);
        int runway=max(abs(dx-64)-26,abs(dz)-480);
        int place=min(min(base,runway),min(max(ax,az)-56,
            max(ax,min(abs(z-MINE),abs(z-CITY)))-83));

        int main=abs(z-highway(x));
        int road=min(main,min(abs(z-cityRoad(x)),abs(z-MINE)));
        int toShore=t==0?dz:-dz;
        road=min(road,max(abs(dx-37),max(-toShore,toShore-740)));
        // Outer routes go across the floodplain. The middle road stops at the ridge.
        int end=max(0,max(MINE-z,z-CITY));
        int gap=ax>=SPACING/2?0:max(0,min(z,1035-z));
        road=min(road,max(max(gap,end),abs(lane)));
        road=min(road,max(ax-1220,abs(z-backRoad(x))));
        road=min(road,max(max(backRoad(x)-z,z-1035),abs(ax-1220)));
        int village=Hamlet.distance(x,z);
        place=min(place,village);
        boolean clear=place<=0;
        road=min(road,min(abs(z-Hamlet.NORTH),abs(z-Hamlet.SOUTH)));
        boolean span=z>=FIRST&&z<=LAST&&abs(lane)<=8;
        boolean valley=z>1050&&z<3940;
        int y;
        double fine=noise(x,z,38), wet=noise(x+1907,z,291);
        if(valley){
            // Braided lower river. A continuous navigation channel plus seasonal islands.
            double q=z-channel(x), bend=85*noise(x,z,187)+19*fine;
            double channel=abs(q+154+55*sin(x*.0029)+bend*.45)-(211+43*wet);
            double arm=abs(q-319-113*sin(x*.00172)-bend)-(73+37*wet);
            double bars=noise(x,z,245)+.38*noise(x,z,90)+.15*fine;
            double bank=min(channel,arm);
            double low=74+max(-22,min(16,bank*.105))+
                (q>30&&q<440?min(0,12*bars-6)*ease(bank/100):0);
            double margin=min(z-FIRST,LAST-z);
            double plateau=96+12*wet+2*fine;
            y=(int)round(blend(plateau,low,ease((margin+55)/290.)));
            if(abs(lane)<140&&margin<180)
                y=(int)round(blend(y,96-0.09*max(0,margin),ease((140-abs(lane))/125.)*ease((180-margin)/120.)));
        }else{
            double rolling=101+19*noise(x+823,z,825)+10*wet+4*noise(x,z,107)+1.4*fine;
            double north=ease((-z-3350)/1600.)*bell((z+6120+450*sin(.0015*x))/1020.);
            double south=ease((z-5100)/1600.)*bell((z-7030-400*sin(x*.001))/870.);
            double relief=(north+south)*(89+63*noise(x,z,485)+28*wet+11*fine);
            double local=bell((z-515-76*sin(.006*x)-36*wet)/236.)*bell(x/750.);
            double ridge=local*(160+28*wet+20*noise(x,z,98)+9*fine);
            double transition=min(abs(z-1050),abs(z-3940));
            y=(int)round(blend(96+12*wet+2*fine,rolling+relief+ridge,ease(transition/106.)));
        }
        double level=ease(min(place/115.,span?1:(road-8)/87.));
        if(z>=FIRST&&z<=LAST)level=1;
        y=min(308,(int)round(blend(LEVEL,y,level)));
        if(road<=7&&!span){
            int along=abs(lane)==road||abs(ax-1220)==road?z:x;
            int k=road==7?SHOULDER:road==6||road==0&&floorMod(along,16)<7?STRIPE:ROAD;
            return new Land(LEVEL,k,lane,false,true);
        }
        int cover;
        if(y<WATER)cover=RIVER;
        else if(y<=WATER+2)cover=SAND;
        else if(y>160+fine*14)cover=STONE;
        else if(clear||road<=10)cover=MEADOW;
        else if(y>121||wet+.38*noise(x,z,141)+.15*fine>.45||valley&&y<84)cover=FOREST;
        else{
            // Rotate and gently warp parcel boundaries, retaining long straight furrows.
            double u=(x*.914+z*.406+75*noise(x,z,980))/355.;
            double v=(z*.914-x*.406+62*noise(z,x,733))/191.;
            int i=(int)floor(u),j=(int)floor(v),plot=hash(i+54,j)%12;
            double edge=min((u-i)*355,(v-j)*191);
            cover=edge<8?HEDGE:edge<13?MEADOW:plot<4?WHEAT:plot<6?SOIL:plot<9?PASTURE:MEADOW;
        }
        return new Land(y,cover,lane,span,clear||road<12||span);
    }
    static int tree(int x,int z,Land l){
        if(l.clear||l.y>158)return 0;
        int frequency=switch(l.cover){case FOREST->87;case HEDGE->79;case MEADOW->3;default->0;};
        int h=hash(x+700,z);
        return h%100<frequency?7+(h/101)%10:0;
    }
}
