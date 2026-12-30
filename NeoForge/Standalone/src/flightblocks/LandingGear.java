package flightblocks;

import org.joml.Quaternionf;

/** The renderer and server use the same local hinge tracks. */
final class LandingGear {
    record Pose(float x,float y,float z,float scaleX,float scaleYZ,Quaternionf rotation){
        Pose(float y,Quaternionf rotation){this(0,y,0,1,1,rotation);}
    }
    private record Rig(float cant,float mainLift,float noseLift,int mainDirection,int noseDirection,float noseOpen,float outerOpen,float innerOpen){}

    // Cant is atan2(lateral axle offset, extended height) in the baked model.
    // The short upward slide seats each wheel below its own well roof.
    private static final Rig MIG=new Rig(.1281f,.06f,.05f,1,-1,90,104,86);
    private static final Rig FENCER=new Rig(.5845f,.36f,.10f,1,-1,88,122,86);
    private static final Rig FLANKER=new Rig(-.0793f,0,.09f,1,1,88,101,86);
    private static final Rig FULLBACK=new Rig(-.0754f,0,.055f,1,-1,88,97,86);
    private static final Rig RAFALE=new Rig(.6925f,.27f,.08f,1,-1,93,131,86);
    private static final Rig FALCON=new Rig(.4600f,.03f,0,1,-1,98,140,86);
    private static final Rig RAPTOR=new Rig(.0877f,.315f,.08f,-1,1,97,62,86);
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

    /** The wheel turns with the leg and ends flat under it. */
    private static boolean twisting(Rig r){return r==FLANKER||r==FALCON||r==RAPTOR;}
    /**
     * Just off the runway. The main wheels sit behind the middle of the aircraft, so a rising nose presses them down onto
     * the strip for a second or two after the lift-off.
     */
    static boolean leaving(float gear,double climb,int ticks,double height){
        return gear>.3&&climb>=0&&ticks<=60&&height<=2.6;
    }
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

    static Pose pose(int id,String name,float retract){
        var table=MotionTable.of(id);
        if(table!=null)return retract>=1&&!name.startsWith("move_fb_door_")?null:table.at("gear",name,retract);
        int leg=leg(name);
        float t=phase(leg,retract);
        boolean nose=leg==0;
        Rig r=rig(id);
        if(name.startsWith("move_fb_door_")){
            // The outer cover of a main leg leans out along the leg.
            int side=name.endsWith("_-1")?-1:1;
            float open=nose?r.noseOpen:side==leg?r.outerOpen:r.innerOpen;
            return new Pose(0,new Quaternionf().rotationZ((float)Math.toRadians(side*open*door(t))));
        }
        // Keep the wheels present until the covers actually meet.
        if(t>=1)return null;
        // Every well is long enough for the complete leg, so the sleeve stays.
        if(name.startsWith("move_fb_strut_"))return new Pose(0,new Quaternionf());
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
