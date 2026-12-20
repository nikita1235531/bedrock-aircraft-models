package flightblocks;


/** Frame-rate independent presentation rules. No simulation state. */
final class Presentation {
    static int detail(int last,double squared,boolean local){
        if(local)return 0;
        int far=last==2?148:168, near=last==0?64:54;
        return squared>far*far?2:squared>near*near?1:0;
    }
    static boolean show(int filter,int kind){
        return switch(filter){case 1->kind==0;case 2->kind<0;case 3->kind>0;default->true;};
    }
    static double blend(double seconds,double rate){
        return seconds<0 || seconds>.5?1:-Math.expm1(-seconds*rate);
    }
    static final class Track {
        double x,z; long time;
        void sample(double tx,double tz,long now){
            double dx=tx-x,dz=tz-z;
            double f=time==0 || dx*dx+dz*dz>256*256?1:blend((now-time)*1e-9,14);
            x+=f*dx;z+=f*dz;time=now;
        }
    }
    static final class Boxes {
        private int[][] rects=new int[64][4];
        private int count;
        void clear(){count=0;}
        void add(int x,int y,int w,int h){
            if(count==rects.length){
                rects=java.util.Arrays.copyOf(rects,count*2);
                for(int i=count;i<rects.length;i++)rects[i]=new int[4];
            }
            int[] r=rects[count++];
            r[0]=x;r[1]=y;r[2]=x+w;r[3]=y+h;
        }
        int place(int x,int y,int w,int h,int limit){
            int fallback=Math.clamp(y,1,Math.max(1,limit-h-1));
            for(int i=0;i<32;i++){
                int t=fallback+(i%2==0?1:-1)*((i+1)/2)*(h+2);
                if(t<1||t+h>=limit)continue;
                boolean busy=false;
                for(int j=0;j<count;j++){
                    int[] r=rects[j];
                    if(x<r[2]+2 && r[0]<x+w+2 && t<r[3]+1 && r[1]<t+h+1){busy=true;break;}
                }
                if(!busy){add(x,t,w,h);return t;}
            }
            return -1;
        }
    }
    static boolean send(boolean identical,long age){
        return !identical || age<0 || age>=10;
    }
}
