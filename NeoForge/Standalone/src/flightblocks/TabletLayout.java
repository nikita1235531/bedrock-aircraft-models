package flightblocks;

/** One source of truth for both drawing and input. Vanilla minimum GUI is 320 x 240. */
record TabletLayout(int start,int top,int rail,int size,int list){
    static final int GAP=6;
    record Rect(int x,int y,int w,int h){
        boolean hit(double px,double py){return px>=x&&px<x+w&&py>=y&&py<y+h;}
    }
    static TabletLayout of(int w,int h){
        boolean wide=w>=450;
        int rail=wide?Math.clamp(w/5,112,156):0;
        int list=Math.clamp(w/4,116,184);
        int bars=wide?64:86;
        int size=Math.min(h-bars,w-12-list-GAP-(wide?rail+GAP:0));
        int left=(w-size-list-GAP-(wide?rail+GAP:0))/2;
        return new TabletLayout(left,(h-size-bars)/2+(wide?26:48),rail,size,list);
    }
    int mapX(){return start+(rail>0?rail+GAP:0);}
    int listX(){return mapX()+size+GAP;}
    int end(){return listX()+list;}
    int head(){return top-(rail>0?21:43);}
    int foot(){return top+size+17;}
    Rect slot(int i,int n){
        if(rail>0)return new Rect(start+4,top+19+32*i,rail-8,29);
        int width=(end()-start+3)/n;
        return new Rect(start+i*width,top-22,width-3,18);
    }
    Rect filter(){return new Rect(mapX(),head(),size,17);}
    Rect tablet(){return new Rect(listX(),head(),list/2-1,17);}
    Rect layer(){return new Rect(listX()+list/2+1,head(),list-list/2-1,17);}
    Rect launch(){return new Rect(listX(),foot(),list,17);}
    Rect action(int i){
        int w=(listX()-start-3)/3;
        return new Rect(start+i*w,foot(),w-3,17);
    }
    Rect zoom(int i){return new Rect(mapX()+size-19,top+5+17*i,15,15);}
}
