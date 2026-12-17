package flightblocks;

import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import java.util.function.Function;

/** Apply after flex, fold and sweep. Set every flag, including on an intact aircraft. */
final class WingPose {
    private static final String[] SIDES={"l","r"};
    private static final String[] CUT={"break","ailbreak"};
    static void apply(Function<String,BoneState> bone,long damage,FlightMotion motion){
        for(int side=0;side<2;side++){
            String suffix="_"+SIDES[side];
            var flex=bone.apply("move_fb_flex"+suffix);
            if(flex!=null)flex.visible=!WingDamage.missing(damage,side);
            boolean gone=WingDamage.broken(damage,side);
            for(int section=0;section<3;section++){
                int stage=WingDamage.stage(WingDamage.lost(damage,side*3+section));
                for(int n=1;n<=2;n++){
                    var mark=bone.apply("move_fb_scar"+section+"_"+n+suffix);
                    if(mark!=null)mark.visible=motion.detail<2 && n==stage && !(section==2 && gone);
                }
            }
            var fold=bone.apply("move_fb_fold"+suffix);
            if(fold!=null)fold.visible=!gone;
            for(String part:CUT){
                var tip=bone.apply("move_fb_"+part+suffix);
                var edge=bone.apply("move_fb_"+part+"cap"+suffix);
                if(tip!=null)tip.visible=!gone;
                if(edge!=null)edge.visible=gone;
            }
            var end=bone.apply("move_fb_tip"+suffix);
            if(end!=null)end.visible=!gone;
            var ail=bone.apply("move_fb_ail"+suffix);
            if(ail!=null)ail.visible=fold==null || !gone;
        }
    }

    static void indicator(DamageState.Paint pen,long damage){
        for(int side=0;side<2;side++)for(int i=0;i<3;i++){
            int lost=WingDamage.lost(damage,side*3+i);
            if(lost==0)continue;
            int x=side==0?10-i*4:20+i*4;
            int color=lost>=100?0xff471e27:lost>=50?0xffff594c:0xffffb44d;
            pen.box(x,14+i,4,4-i,color);
        }
    }
}
