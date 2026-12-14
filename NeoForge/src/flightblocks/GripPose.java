package flightblocks;

import org.joml.Vector3f;

/** Grip centres in the same mirrored model pixels as the baked control bones. */
final class GripPose {
    static float pitch(float input){return input*.32f;}
    static float turn(float input){return -input*.28f;}
    static float throttle(float power){return .48f-Math.clamp(power,0f,1.5f)*.7f;}

    static Vector3f grip(boolean dual,boolean flank,int seat,boolean stick,float turn,float pitch,float power){
        float side=seat==0?-1:1;
        if(stick) return new Vector3f(0,2.85f,0).rotateZ(turn(turn)).rotateX(pitch(pitch))
            .add(dual?side*5.6f:0,dual?46.687f:flank?51.427f:45.987f,dual?-91.68f:flank?-82.61f:-74.338f);
        return new Vector3f(0,1.59f,0).rotateX(throttle(power))
            .add(dual?side*10.22f:-5.12f,dual?48.628f:flank?52.068f:46.628f,dual?-90.98f:flank?-83.06f:-74.788f);
    }
}
