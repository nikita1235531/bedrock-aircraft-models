package flightblocks;

/** Modulates the exterior only. The same coordinates meet at panel seams. */
final class Livery {
    static final int COUNT=3;
    static int valid(int index){return index>=0&&index<COUNT?index:0;}

    static boolean painted(String n){
        return n.equals("airframe")||n.equals("pilot_shell_body")||n.equals("pilot_spine")
            ||n.startsWith("pilot_wing_")||n.startsWith("pilot_intake_")||n.startsWith("pilot_fairing_")
            ||n.startsWith("duct_")||n.startsWith("pilot_fin_")||n.startsWith("move_fb_tail_")
            ||n.startsWith("move_fb_rudder_")||n.startsWith("move_fb_ail")||n.startsWith("move_fb_flap_")
            ||n.startsWith("move_fb_canard_")||n.startsWith("move_fb_break_")||n.startsWith("move_fb_tip_")
            ||n.startsWith("move_fb_flex_")||n.startsWith("move_fb_midwing_")||n.startsWith("move_fb_sweep_")
            ||n.startsWith("move_fb_fold_")||n.equals("move_fb_brake")
            ||n.startsWith("leading_edge_")||n.startsWith("aft_fairing_")||n.startsWith("strake_")
            ||n.equals("turtledeck")||n.equals("intake");
    }

    static int tint(int scheme,int rgb,float x,float y,float z){
        if(scheme==0)return rgb;
        double field=Math.sin(1.33*x+.57*z+.61*y)+.59*Math.sin(1.53*z-.81*x)+.38*Math.cos(2.84*x+z-y);
        int color=scheme==1 ? (field<-.52?0x52769a:field<.45?0x89b3ce:0xd9f0ff)
                           : (field<-.52?0x626e53:field<.45?0xb5ab76:0xffe6bc);
        return (rgb>>16&255)*(color>>16)/255<<16 | (rgb>>8&255)*(color>>8&255)/255<<8 | (rgb&255)*(color&255)/255;
    }
}
