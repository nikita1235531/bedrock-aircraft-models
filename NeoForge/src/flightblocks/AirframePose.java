package flightblocks;

import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import java.util.function.Function;

/** Client-only transforms in Bedrock pixels. The baker mirrors the X axis. */
final class AirframePose {
    private AirframePose() {}

    static void apply(Function<String, BoneState> bone, FlightMotion m, float sweep) {
        apply(bone, m, sweep, 0L);
    }

    static void apply(Function<String, BoneState> bone, FlightMotion m, float sweep, long damage) {
        BoneState brake = bone.apply("move_fb_brake");
        if (brake != null) {
            float angle = .72f * FlightMotion.ease(m.brake);
            brake.rotation.rotateX(-angle);
            // Keep the bottom rear edge inside the 25-pixel opening as it lifts.
            brake.z += .035f;
            brake.zScale = Math.min(.997f, (24.93f - 5.2f * (float)Math.sin(angle)) / (25f * (float)Math.cos(angle)));
        }
        float open=m.doorOpen();
        boolean fencer=bone.apply("move_fb_span_l")!=null;
        boolean flanker=bone.apply("move_fb_fold_l")!=null;
        for (int side : new int[]{1, -1}) {
            String suffix = side == 1 ? "l" : "r";
            BoneState wing=bone.apply("move_fb_flex_"+suffix);
            if(wing!=null)wing.rotation.rotateZ(-side*m.flex*(1-FlightMotion.ease(m.fold*10)));
            BoneState nozzle=bone.apply("move_fb_nozzle_"+suffix);
            if(nozzle!=null)nozzle.xScale=nozzle.yScale=m.aperture();
            for(int leg=-1;leg<=1;leg++){
                BoneState door=bone.apply("move_fb_door_"+leg+"_"+suffix);
                if(door==null)continue;
                // The closed bay is already covered by the continuous belly mesh.
                door.visible=open>0 && m.detail<2;
                float slope=leg==0 ? (fencer?.043f:flanker?.038f:.046f)
                                   : (fencer?-.078f:flanker?-.012f:.008f);
                // Keep the leaves outside the wheel track during retraction.
                boolean outside=leg!=0 && side==-leg;
                float reach=leg==0?0:outside?(flanker?2.45f:2.1f):1.6f;
                door.x-=side*reach*open;
                door.rotation.rotateX(slope).rotateZ(-side*(outside?2.12f:1.32f)*open);
            }
            BoneState tail=bone.apply("move_fb_tail_"+suffix);
            if(tail!=null){
                float angle=-.24f*m.pitch+side*.06f*m.turn;
                if(!fencer)angle*=.52f;
                tail.rotation.rotateX(angle);
                // Keep the inboard edge below the fin as the stabilator tilts.
                if(!fencer)tail.y-=(flanker?19f:16f)*Math.abs((float)Math.sin(angle));
            }
            BoneState span = bone.apply("move_fb_span_" + suffix);
            if (span != null) sweepWing(bone, suffix, side, span, sweep);
            BoneState fold = bone.apply("move_fb_fold_" + suffix);
            float controls = 1f;
            if (fold != null) {
                // Centre the controls first, including on a mid-fold reversal.
                controls -= FlightMotion.ease(m.fold * 10f);
                fold.x-=side*.035f;
                fold.rotation.rotateZ(-side * (float)(Math.PI / 2) * FlightMotion.ease((m.fold - .1f) / .9f));
            }
            BoneState flap = bone.apply("move_fb_flap_" + suffix);
            if (flap != null) {
                // Leave a narrow seam between independently rotating panels.
                flap.xScale=.997f;
                flap.x-=side*.045f;
                flap.z+=.065f;
                float limit=flanker?.195f:fencer?.19f:.38f;
                flap.rotation.rotateX(limit * FlightMotion.ease(m.flaps) * controls);
            }
            BoneState ail = bone.apply("move_fb_ail_" + suffix);
            if (ail != null) {
                float angle = side * .30f * m.aileron * controls * WingDamage.control(damage, side==1 ? 0 : 1);
                ail.rotation.rotateX(angle);
                // Edge clearance is the hinge radius projected onto Z.
                float radius = span != null ? 1.94f : fold != null ? 1.83f : 2.51f;
                ail.z += radius * Math.abs((float)Math.sin(angle));
            }
            BoneState rudder = bone.apply("move_fb_rudder_" + suffix);
            if (rudder != null) {
                float angle = -.32f * m.turn;
                rudder.rotation.rotateY(angle);
                float radius = span != null ? 1.5f : fold != null ? 2.54f : 3.96f;
                rudder.z += radius * Math.abs((float)Math.sin(angle));
            }
        }
        WingPose.apply(bone,damage,m);
    }

    private static void sweepWing(Function<String, BoneState> bone, String suffix, int side, BoneState span, float sweep) {
        if (sweep <= 0f) return;
        // A rigid rotation pushes the trailing edge through the fixed wing.
        // Instead sweep the span vector (1, .46) along the leading edge and
        // keep the entire root chord stationary: (x,z) -> (a*x, z+b*x).
        double angle = .49 * sweep;
        double a = Math.cos(angle) - .46 * Math.sin(angle);
        double b = Math.sin(angle) + .46 * (Math.cos(angle) - 1);
        // Two nested rotations and a scale implement this shear (2D SVD).
        double sum = Math.atan2(b, a + 1), diff = Math.atan2(b, a - 1);
        double major = Math.hypot(a + 1, b), minor = Math.hypot(a - 1, b);
        span.rotation.rotateY(side * (float)((sum + diff) / 2));
        span.xScale = (float)((major + minor) / 2);
        span.zScale = (float)((major - minor) / 2);
        bone.apply("move_fb_sweep_" + suffix).rotation.rotateY(side * (float)((sum - diff) / 2));
        for (String group : new String[]{"inner", "mid", "outer"}) {
            BoneState mount = bone.apply("move_fb_" + group + "_" + suffix);
            float dx = 16f * (mount.definition().pivotX() - span.definition().pivotX());
            mount.x += (float)(a - 1) * dx;
            mount.z -= side * (float)b * dx;
        }
    }
}
