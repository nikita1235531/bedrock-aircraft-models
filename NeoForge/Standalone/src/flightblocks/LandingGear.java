package flightblocks;

import org.joml.Quaternionf;

/** The renderer and server use the same local hinge tracks. */
final class LandingGear {
    record Pose(float x,float y,float scaleX,float scaleYZ,Quaternionf rotation){
        Pose(float y,Quaternionf rotation){this(0,y,1,1,rotation);}
    }
    private record Rig(float cant,float mainLift,float noseLift,int mainDirection,int noseDirection,float mainWidth,float noseWidth){}

    // Cant is atan2(lateral axle offset, extended height) in the baked model.
    // The short upward slide seats each wheel below its own well roof.
    private static final Rig MIG=new Rig(.1281f,.06f,.05f,1,-1,.21f,.28f);
    private static final Rig FENCER=new Rig(.5845f,.36f,.10f,1,-1,.408f,.301f);
    private static final Rig FLANKER=new Rig(-.0793f,0,.09f,1,1,.42f,.398f);
    private static final Rig FULLBACK=new Rig(-.0754f,0,.055f,1,-1,.396f,.30f);
    private static final Rig RAFALE=new Rig(.6925f,.27f,.08f,1,-1,.28f,.235f);
    private static final Rig FALCON=new Rig(.4600f,.03f,0,1,-1,.265f,.216f);
    private static final Rig RAPTOR=new Rig(.0877f,.315f,.08f,-1,1,.236f,.237f);
    private static Rig rig(int id){
        return switch(id){
            case 0,1 -> MIG;
            case 2,3 -> FENCER;
            case 4,5 -> FLANKER;
            case 6 -> FULLBACK;
            case FlightBlocks.RAFALE -> RAFALE;
            case FlightBlocks.F16C -> FALCON;
            case FlightBlocks.F22 -> RAPTOR;
            default -> throw new IllegalArgumentException("Unknown airframe "+id);
        };
    }

    private static boolean hinged(Rig r){return r==FENCER||r==RAFALE||r==MIG||r==FLANKER||r==FULLBACK||r==FALCON||r==RAPTOR;}
    /** The wheel turns with the leg and ends flat under it. */
    private static boolean twisting(Rig r){return r==FLANKER||r==FALCON||r==RAPTOR;}
    static float settle(int variant,float extension){
        return 0;
    }
    static boolean moving(String n){
        return n.startsWith("move_gear_")||n.startsWith("move_fb_door_")
            ||n.startsWith("move_fb_bogie_")||n.startsWith("move_fb_strut_");
    }
    static int leg(String n){
        int i=n.startsWith("move_gear_")?10:n.startsWith("move_fb_door_")?13:14;
        return n.charAt(i)=='-'?-1:n.charAt(i)-'0';
    }
    private static float smooth(float t){
        t=Math.clamp(t,0f,1f);
        return t*t*(3-2*t);
    }
    static float phase(int leg,float retract){
        return Math.clamp((retract-(leg==0?.055f:0))/.945f,0f,1f);
    }
    static float fold(float t){return smooth((t-.18f)/.64f);}
    static float door(float t){return smooth((1-t)/.18f);}

    private static final double RADIUS=.043;
    private static final double TURN=RADIUS*Math.PI/2;

    // Straight across the belly, then a quarter circle up the side of the well.
    private static double along(double d){
        return d<=0?d:d>=TURN?RADIUS:RADIUS*Math.sin(d/RADIUS);
    }
    private static double above(double d){
        return d<=0?0:d>=TURN?RADIUS+d-TURN:RADIUS*(1-Math.cos(d/RADIUS));
    }
    private static Pose cover(String name,float width,float open){
        int side=name.endsWith("_-1")?-1:1;
        int index=name.charAt(name.length()-(side<0?4:3))-'0';
        double length=width-.055,step=length/8;
        double a=open*(length+TURN)-index*step,b=a-step;
        double ax=along(a),bx=along(b),ay=above(a),by=above(b);
        double turn=side*Math.atan2(ay-by,ax-bx);
        return new Pose((float)(side*((ax+bx)/2+(index+.5)*step)),(float)((ay+by)/2),
            (float)(Math.hypot(ax-bx,ay-by)/step),1,new Quaternionf().rotationZ((float)turn));
    }

    static Pose pose(int id,String name,float retract){
        int leg=leg(name);
        float t=phase(leg,retract);
        boolean nose=leg==0;
        Rig r=rig(id);
        if(name.startsWith("move_fb_door_")){
            if(hinged(r)){
                // Hinged covers. The outer main one leans out along the leg.
                int side=name.endsWith("_-1")?-1:1;
                float open=nose?r==RAFALE?93:r==MIG?90:r==FALCON?98:r==RAPTOR?97:88:side==leg?r==RAFALE?131:r==MIG?104:r==FLANKER?101:r==FULLBACK?97:r==FALCON?140:r==RAPTOR?62:122:86;
                return new Pose(0,new Quaternionf().rotationZ((float)Math.toRadians(side*open*door(t))));
            }
            Pose panel=cover(name,nose?r.noseWidth:r.mainWidth,door(t));
            return panel;
        }
        // Keep the wheels present until the covers actually meet.
        if(t>=1)return null;
        // Shorten the sleeve only as the tyre reaches the rim. The axle is a
        // sibling, so it follows the full hinge arc even after the sleeve hides.
        if(name.startsWith("move_fb_strut_")){
            // These wells are long enough for the complete leg.
            if(hinged(r))return new Pose(0,new Quaternionf());
            float start=nose?.60f:.55f;
            float size=1-smooth((t-start)/.13f);
            return size<.001f?null:new Pose(0,0,size,size,new Quaternionf());
        }
        // The Raptor's leg keeps its lean until it is clear of the sill.
        float align=r==RAPTOR&&!nose?smooth((t-.46f)/.34f):smooth((t-.18f)/.31f);
        float pitch=(nose?r.noseDirection:r.mainDirection)*(float)(Math.PI/2)*
            (nose?fold(t):smooth((t-.32f)/.50f));
        boolean twist=twisting(r)&&(!nose||r==FALCON);
        var q=new Quaternionf().rotationX(pitch);
        // The Raptor's wheel stops parallel to the slanted side of the hull.
        if(twist)q.rotateY((nose?1:-leg)*(r==RAPTOR?-.6468f*align:(float)(Math.PI/2)*smooth((t-.22f)/.46f)));
        q.rotateZ(-leg*r.cant*align);
        // Keep the axle level.
        if(name.startsWith("move_fb_bogie_")){
            // Undo the cant, so that a turned wheel lies exactly flat.
            if(twist)return new Pose(0,new Quaternionf().rotationZ(nose?0:leg*r.cant*align));
            q.conjugate();
            // The tandem truck stays level and rolls flat under its leg.
            if(r==FULLBACK&&!nose)q.rotateZ(-leg*(float)(Math.PI/2)*smooth((t-.22f)/.46f));
            return new Pose(0,q);
        }
        float lift=nose?r.noseLift*fold(t):r.mainLift*(.84f*align+.16f*fold(t));
        return new Pose(lift,q);
    }
}
