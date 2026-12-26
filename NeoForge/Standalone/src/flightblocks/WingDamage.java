package flightblocks;

/** Six independent bytes of accumulated damage. The first three belong to the left wing. */
enum WingDamage {
    RAPTOR(2.1,3.9,5.55,6.67,1.82),
    FALCON(1.04,2.4,3.8,4.93,1.86),
    DELTA(1.15,2.5,4.2,5.45,2.41),
    MIG(1.7,3.2,4.72,5.51,1.98),
    FLANKER(2.1,3.9,5.875,7.18,2.66),
    FENCER(2.56,4.55,6.80,8.96,2.89);

    final double root,mid,cut,span,height;
    WingDamage(double root,double mid,double cut,double span,double height){
        this.root=root;this.mid=mid;this.cut=cut;this.span=span;this.height=height;
    }

    // Work in vehicle coordinates. Undo the same sweep shear as AirframePose.
    int zone(double x,double y,double z,float sweep,float fold){
        double r=Math.abs(x),chord=-z;
        if(this==FENCER && r>=root){
            double angle=.49*sweep;
            double offset=(r-root)/(Math.cos(angle)-.46*Math.sin(angle));
            r=root+offset;
            chord-=offset*(Math.sin(angle)+.46*(Math.cos(angle)-1));
        }
        if(this==FLANKER && fold>0){
            double a=fold*Math.PI/2,dx=r-cut,dy=y-height;
            double outward=dx*Math.cos(a)+dy*Math.sin(a);
            if(outward>0 && Math.abs(dy*Math.cos(a)-dx*Math.sin(a))<.55){
                r=cut+outward;y=height;
            }
        }
        if(r<root || r>span+.20 || Math.abs(y-height)>.64)return -1;
        double front=leadingEdge(r);
        double rear=this==FALCON?3:this==FENCER?3.56+.29*r:this==MIG?3.81:4.54;
        if(chord<front-.38 || chord>rear+.28)return -1;
        return (x>0?0:3)+(r>=cut?2:r>=mid?1:0);
    }

    double leadingEdge(double r){
        return switch(this){
            case FALCON -> .79*r-2.52;
            case RAPTOR -> .96*r-4;
            case DELTA -> 1.32*r-4.1;
            case MIG -> .95*r-3.32;
            case FLANKER -> r<3.6?-1.35:.86*r-3.8;
            case FENCER -> .46*r+.15;
        };
    }

    static WingDamage layout(int variant){return variant==FlightBlocks.F22?RAPTOR:variant==FlightBlocks.F16C?FALCON:variant==FlightBlocks.RAFALE?DELTA:variant<2?MIG:variant<4?FENCER:FLANKER;}

    // Bedrock left is negative X after baking. Section cuts and intact tips are exclusive.
    static boolean visible(String bone,long damage,boolean flanker){
        // Su-24 spoilers are overlay plates above an already complete wing skin.
        if(bone.startsWith("move_fb_spoiler_"))return false;
        int side=bone.endsWith("_l")?0:1;
        if(bone.startsWith("move_fb_flex_"))return !missing(damage,side);
        boolean gone=broken(damage,side);
        if(bone.startsWith("move_fb_scar")){
            int section=bone.charAt(12)-'0', severity=bone.charAt(14)-'0';
            return !(section==2&&gone)&&stage(lost(damage,side*3+section))==severity;
        }
        if(bone.startsWith("move_fb_breakcap_")||bone.startsWith("move_fb_ailbreakcap_"))return gone;
        if(bone.startsWith("move_fb_break_")||bone.startsWith("move_fb_ailbreak_")||
           bone.startsWith("move_fb_tip_")||bone.startsWith("move_fb_fold_")||
           (flanker&&bone.startsWith("move_fb_ail_")))return !gone;
        return true;
    }

    static int lost(long damage,int zone){return (int)(damage >>> (zone*8))&255;}
    static long hit(long damage,int zone,int amount){
        if(zone<0 || zone>=6)return damage;
        int shift=8*zone;
        return (damage & ~(255L<<shift)) | ((long)Math.clamp(lost(damage,zone)+amount,0,100)<<shift);
    }
    static long impact(long damage,int zone,float points){
        if(zone<0||zone>=6||points<=0||!Float.isFinite(points))return damage;
        int base=zone/3*3;
        if(missing(damage,zone/3))return damage;
        long next=hit(damage,zone,Math.round(Math.min(points,100)*1.6f));
        // A heavy strike at the tip sheds the end panel. A broken spar drops the wing.
        if(zone==base+2)return points>=22?hit(next,zone,100):next;
        if(points>=28||lost(next,zone)>=100)return hit(next,base,100);
        return next;
    }
    static long repair(long damage,int amount){
        for(int i=0;i<6;i++)damage=hit(damage,i,-amount);
        return damage;
    }
    static int worst(long damage,int side){
        int i=side*3;
        return Math.max(lost(damage,i),Math.max(lost(damage,i+1),lost(damage,i+2)));
    }
    static boolean missing(long damage,int side){return lost(damage,side*3)>=100;}
    static boolean jammed(long damage,int side){return missing(damage,side) || lost(damage,side*3+1)>=75;}
    static boolean broken(long damage,int side){return lost(damage,side*3+2)>=100;}
    static int stage(int loss){return loss>=50?2:loss>0?1:0;}
    static float control(long damage,int side){
        return jammed(damage,side)?0:1f-lost(damage,side*3+2)*.01f;
    }
    static float pull(long damage){
        // Positive roll banks right. Symmetric damage cancels.
        float bias=(missing(damage,1)?.40f:0)-(missing(damage,0)?.40f:0);
        return bias+(worst(damage,1)-worst(damage,0))*.0015f;
    }
}
