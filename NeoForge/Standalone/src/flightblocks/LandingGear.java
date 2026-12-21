package flightblocks;

/** Local translations followed by rotation at the bone's own hinge. */
final class LandingGear {
    record Pose(float x,float y,float pitch,float roll,float yaw){
        org.joml.Quaternionf rotation(){
            return new org.joml.Quaternionf().rotationXYZ((float)Math.toRadians(pitch),
                (float)Math.toRadians(yaw),(float)Math.toRadians(roll));
        }
    }

    static float settle(int variant,float extension){
        return variant==FlightBlocks.RAFALE?.14f*extension:0;
    }

    static boolean moving(String n){
        return n.startsWith("move_gear_")||n.startsWith("move_fb_door_")||n.startsWith("move_fb_bogie_");
    }
    static int leg(String n){
        int i=n.startsWith("move_gear_")?10:n.startsWith("move_fb_bogie_")?14:13;
        return n.charAt(i)=='-'?-1:n.charAt(i)-'0';
    }
    private static float smooth(float t){
        t=Math.clamp(t,0f,1f);
        return t*t*(3-2*t);
    }
    // A single reversible track. The main pair moves together; nose gear trails slightly.
    static float phase(int leg,float retract){
        return Math.clamp((retract-(leg==0?.055f:0))/.945f,0f,1f);
    }
    static float fold(float t){return smooth((t-.18f)/.64f);}
    static float door(float t){return smooth((1-t)/.18f);}

    static Pose pose(int id,String name,float retract){
        int leg=leg(name);
        float t=phase(leg,retract), f=fold(t);
        if(name.startsWith("move_fb_door_")){
            float open=door(t);
            int hinge=name.endsWith("_-1")?-1:1;
            // F-16C uses its original single, baked-open cover at each leg.
            if(id==FlightBlocks.F16C)return new Pose(0,0,0,hinge*(18*open*smooth(t/.18f)-125*(1-open)),0);
            if(open<=.001f)return null; // original continuous belly when stowed
            float initial=leg==0?68:id<2?94:id==6||id==7?82:72;
            float angle=initial+((leg==0?88:id==7?104:id<2?98:92)-initial)*smooth(t/.18f);
            return new Pose(0,0,0,hinge*angle*open,0);
        }
        if(f>=.9999f)return null;
        if(name.startsWith("move_fb_bogie_"))return new Pose(0,0,-80*f,0,0);
        boolean nose=leg==0;
        float pitch=switch(id){
            case 0,1,2,3 -> nose?-90:90;
            case 4,5 -> nose?103:94;
            case 6 -> 92;
            case FlightBlocks.F16C -> nose?-90:90;
            case FlightBlocks.F22 -> nose?92:-88;
            default -> -88;
        };
        float inward=switch(id){
            case 0,1 -> .21f;
            case 2,3 -> .32f;
            case 4,5 -> 0;
            case 6 -> .23f;
            case FlightBlocks.F16C -> .48f;
            default -> 0;
        };
        float lift=switch(id){
            case 4,5 -> .10f;
            case FlightBlocks.F16C -> .14f;
            default -> .43f;
        };
        float slide=id==FlightBlocks.F16C?smooth((t-.05f)/.44f):f;
        return new Pose(-leg*inward*slide,lift*f,pitch*f,0,0);
    }
}
