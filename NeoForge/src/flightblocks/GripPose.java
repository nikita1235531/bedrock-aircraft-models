package flightblocks;

import org.joml.Vector3f;

/** Grip centres in the same mirrored model pixels as the baked control bones. */
final class GripPose {
    static float pitch(float input){return input*.32f;}
    static float turn(float input){return -input*.28f;}
    static float throttle(float power){return .48f-Math.clamp(power,0f,1.5f)*.7f;}

    // Vehicle camera coordinates rotate 180 degrees around Y in the model pass.
    static float seatX(int seat){return seat==0?.338f:-.338f;}
    static String controlSeat(int seat){return seat==0?"right":"left";}

    static Vector3f anchor(com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState bone,
                           boolean stick, org.joml.Matrix4fc transform){
        return anchor(bone,stick,transform,1);
    }

    static Vector3f anchor(com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState bone,
                           boolean stick, org.joml.Matrix4fc transform,float fit){
        var pivot=bone.definition();
        return new Vector3f(pivot.pivotX(),pivot.pivotY(),pivot.pivotZ())
            .add(0, (stick?2.086f:1.59f)*fit/16f, stick?.073f*fit/16f:0)
            .mulPosition(transform).mul(16);
    }
}
