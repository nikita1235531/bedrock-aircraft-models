package flightblocks;

import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;

/** Local axes and linear timing of gear_up and gear_down in the two BB projects. */
final class FlankerGear {
    private FlankerGear() {}

    static void apply(BoneState leg, BoneState wheel, BoneState hatch, int side, boolean tandem, FlightMotion m) {
        float travel=Math.clamp(m.gear/.7f,0f,1f);
        float close=Math.clamp((m.gear-.7f)/.3f,0f,1f);
        float legDegrees=side==0 ? (tandem?115f:-90f) : -side*(tandem?99.375f:102.5f);
        float doorDegrees=side==0 ? -102.5f : -side*117.5f;
        hatch.rotation.rotateZ((float)Math.toRadians(doorDegrees*close));
        if(side==0)leg.rotation.rotateX((float)Math.toRadians(legDegrees*travel));
        else leg.rotation.rotateZ((float)Math.toRadians(legDegrees*travel));
        leg.visible=travel<1;
        if(wheel==null)return;
        wheel.visible=leg.visible;
        if(side==0)wheel.rotation.rotateY(-m.steer*(1-travel));
        double radius=side==0?5.8939:8.679615;
        wheel.rotation.rotateX((float)((-m.wheel/radius)%(2*Math.PI)));
    }
}
