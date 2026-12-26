package flightblocks;

import net.minecraft.world.phys.Vec3;

/** Desired positions in the pilot's horizontal frame, in blocks. */
enum TrainingRoute {
    TARGET, IR, SARH;

    Vec3 offset(int tick,int variant,int ready,int dodge){
        // Heavy aircraft reverse more slowly than fighters.
        double tempo=switch(variant){
            case 2,3,6 -> .78;
            case 0,1,7,8 -> 1.15;
            default -> 1;
        };
        double t=tick*tempo;
        double side=(variant&1)==0?1:-1;
        if(this==TARGET){
            double weave=34*Math.sin(t*.028)+14*Math.sin(t*.051);
            return new Vec3(side*weave+48*dodge,20+10*Math.sin(t*.019)+14*Math.abs(dodge),
                144+22*Math.sin(t*.013));
        }
        // Close before a practice shot, then peel off and set up another pass.
        double progress=ready<0?-ready/140.0:Math.min(1,ready/80.0);
        double approach=progress*progress*(3-2*progress);
        double reset=ready<0?Math.sin(-ready*Math.PI/140):0;
        if(this==IR){
            return new Vec3(-side*(26+13*Math.sin(t*.023)+32*reset)*(1-.8*approach),
                9+4*Math.sin(t*.032)+10*reset,-112+48*approach-12*reset);
        }
        return new Vec3(side*(34+18*Math.sin(t*.012))*(1-.65*approach),
            32+8*Math.sin(t*.016)-15*approach,-160+74*approach);
    }
}
