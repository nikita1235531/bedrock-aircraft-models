package flightblocks;

/**
 * Exhaust of every missile. The engine type, the phases and the amount of smoke follow published
 * descriptions where they exist (see FlightBlocks-VFX.md). Colours and sizes are art direction,
 * in blocks and ticks, and never feed back into the flight model.
 */
enum MotorStyle {
    // Single-thrust motor of the basic R-27. Full, slightly wavy white column.
    R27(flash(F.BLOOM,.36f,5),
        plume(J.CONE,.095f,1.85f,0xfff4cf,0xffa63a,0xff5a1a).pulse(.07f,3.1f),
        wake(W.WAVY,0xe4e2dc,.86f).size(.52f,3.2f,215).shape(.30f,.115f).lift(.006f)),
    // PRD-259: thrust changes over the burn, so the small flame flickers and the trail breaks up.
    R60(flash(F.PIN,.18f,3),
        plume(J.NEEDLE,.048f,.90f,0xfffbe0,0xffc24a,0xff7a24).pulse(.24f,1.35f).phases(.45f,.55f),
        wake(W.RAGGED,0xd3d4d6,.48f).size(.27f,2.7f,85).shape(.05f,.33f).lift(.003f)),
    // Gas vanes in the nozzle swing the jet. The known heavy trail winds into a corkscrew.
    R73(flash(F.STAR,.25f,4),
        plume(J.CONE,.073f,1.30f,0xfff6da,0xffb04a,0xff6420).pulse(.10f,4.6f).vector(9),
        wake(W.HELIX,0xf0efea,.80f).size(.36f,3.0f,175).shape(.42f,.21f).lift(.005f)),
    // Single-mode motor with a long narrow nozzle between the lattice fins.
    R77(flash(F.DISC,.31f,4),
        plume(J.CELLS,.060f,1.75f,0xfffdf0,0xffcf6e,0xff8a3a).pulse(.05f,5.2f).cells(4),
        wake(W.THREAD,0xdcdde0,.56f).size(.30f,2.3f,120).shape(.04f,.1f).lift(.003f)),
    // TRI 60-30 turbojet: one soft white puff on start, then only hot air.
    STORM(flash(F.SOFT,.15f,8),
        plume(J.HAZE,.118f,1.40f,0xffe9cc,0xd9b48a,0x51616a).pulse(.04f,2.2f),
        wake(W.PUFF,0xeef0f2,.58f).size(.46f,2.8f,90).shape(.10f,.42f).lift(.010f)),
    // The same engine. The French round gets a thinner, bluish start wisp that curls once.
    SCALP(flash(F.SOFT,.12f,6),
        plume(J.HAZE,.105f,1.10f,0xe8eeff,0xa9b8cc,0x4c5a6b).pulse(.06f,3.4f),
        wake(W.HELIX,0xd5dde6,.44f).size(.30f,2.6f,70).shape(.34f,.30f).lift(.012f)),
    // Short reduced-smoke booster, then a throttled ducted rocket with a steady pale green jet.
    METEOR(flash(F.STAR,.39f,5),
        plume(J.RAM,.082f,1.90f,0xfff8e2,0xffb856,0xff6e2a).pulse(.05f,2.7f).cruise(0xf4ffe9,0xa8e58c,.62f),
        wake(W.RIBBON,0xd6d8cd,.50f).size(.34f,2.4f,120).shape(.05f,.1f).lift(.003f).after(.17f)),
    // Low-signature motor with thrust vectoring. Pale, clean, short.
    MICA(flash(F.PIN,.21f,3),
        plume(J.CONE,.058f,1.25f,0xffffff,0xffe39a,0xffa65a).pulse(.08f,5.8f).vector(7),
        wake(W.THREAD,0xeceef2,.34f).size(.25f,2.4f,80).shape(.03f,.1f).lift(.003f)),
    // Boost-only reduced-smoke motor: a long white needle over a thin broken line.
    AIM120C(flash(F.DISC,.26f,4),
        plume(J.NEEDLE,.063f,2.30f,0xffffff,0xfff0bc,0xffb765).pulse(.04f,6.4f),
        wake(W.RAGGED,0xe8eaee,.36f).size(.30f,2.2f,95).shape(.03f,.17f).lift(.002f)),
    // Reduced-smoke Mk 36 descendant. Slim plume, thin wavering thread.
    AIM9(flash(F.BLOOM,.24f,4),
        plume(J.NEEDLE,.056f,1.45f,0xfffef2,0xffd884,0xff9440).pulse(.09f,4.1f),
        wake(W.WAVY,0xe9ebee,.40f).size(.24f,2.5f,105).shape(.16f,.24f).lift(.004f)),
    // No published prototype. A two-pulse motor of our own with a violet edge.
    RAVEN(flash(F.DOUBLE,.30f,6),
        plume(J.CELLS,.077f,1.70f,0xfaf2ff,0xc9a4ff,0x7a4dff).pulse(.13f,2.4f).cells(3).phases(.40f,.70f),
        wake(W.BRAID,0xcfcbd8,.52f).size(.28f,2.6f,130).shape(.24f,.16f).lift(.004f)),
    // Solid booster in the tail, then an RDK-300 turbojet in the gondola under the body.
    KH59M(flash(F.DOUBLE,.43f,7),
        plume(J.BOOSTED,.126f,1.80f,0xfff0c4,0xff9a34,0xe8501a).pulse(.10f,2.0f).cruise(0xffe2c0,0x8a96a0,.7f),
        wake(W.PUFF,0xcfcac0,.88f).size(.66f,3.4f,230).shape(.16f,.20f).lift(.011f)),
    // Same energy motor as the ER. The infrared round is drawn with a warmer flame and a rolling column.
    R27ET(flash(F.STAR,.34f,4),
        plume(J.CONE,.090f,2.20f,0xffeebb,0xff9430,0xf04a14).pulse(.09f,2.7f).phases(.55f,.72f),
        wake(W.ROLL,0xdcd7cd,.82f).size(.50f,3.0f,205).shape(.26f,.15f).lift(.007f)),
    // Longer single-mode burn, less smoke than the R-77.
    R771(flash(F.PIN,.28f,5),
        plume(J.CELLS,.058f,1.95f,0xffffff,0xffdf92,0xffa04a).pulse(.04f,5.6f).cells(5),
        wake(W.RIBBON,0xdfe2e6,.40f).size(.28f,2.1f,100).shape(.03f,.1f).lift(.002f)),
    // The long "energy" motor: strongest flame and longest trail of the air-to-air rounds.
    R27ER(flash(F.DOUBLE,.41f,7),
        plume(J.CONE,.109f,2.60f,0xfff7d8,0xffb044,0xff5e1c).pulse(.06f,2.3f).phases(.50f,.75f),
        wake(W.HELIX,0xe9e7e0,.95f).size(.56f,3.3f,250).shape(.34f,.10f).lift(.006f)),
    // Fixed-thrust motor of a 660 kg missile: wide bell flame, dirty rolling clouds.
    KH29(flash(F.BLOOM,.59f,8),
        plume(J.BELL,.167f,2.16f,0xffefbe,0xff8e2c,0xd9400f).pulse(.12f,1.7f),
        wake(W.ROLL,0xb9b1a4,.96f).size(.74f,3.6f,260).shape(.40f,.12f).lift(.012f)),
    // Booster to about Mach 1.8, then a kerosene ramjet: blue shock diamonds and hardly any smoke.
    KH31(flash(F.DISC,.48f,6),
        plume(J.RAM,.135f,2.53f,0xfff3cc,0xffa23a,0xf4561a).pulse(.07f,2.5f).cruise(0xeaf3ff,0x7fb2ff,.95f),
        wake(W.PUFF,0xe2e0da,.92f).size(.62f,3.5f,225).shape(.12f,.13f).lift(.008f).after(.07f)),
    // Reduced smoke and thrust vectoring. The faintest trail of the short-range rounds.
    AIM9X(flash(F.PIN,.16f,3),
        plume(J.NEEDLE,.045f,.95f,0xffffff,0xffecb4,0xffb878).pulse(.07f,6.1f).vector(8),
        wake(W.THREAD,0xf1f3f6,.24f).size(.20f,2.1f,60).shape(.02f,.1f).lift(.002f)),
    // Dual thrust: a bright kick, then a weak sustainer. Reduced-smoke motor since the D model.
    AGM65(flash(F.STAR,.52f,6),
        plume(J.BELL,.130f,1.68f,0xfff2ca,0xffa03e,0xe65a1c).pulse(.10f,2.9f).phases(.22f,.42f),
        wake(W.PUFF,0xcbc3b4,.66f).size(.50f,2.9f,150).shape(.20f,.26f).lift(.010f)),
    // Close relative of the C. Smaller flash, almost clean.
    AIM120D(flash(F.PIN,.19f,3),
        plume(J.CELLS,.055f,2.05f,0xffffff,0xfff6d4,0xffcb8c).pulse(.03f,7.0f).cells(6),
        wake(W.RIBBON,0xf0f2f5,.24f).size(.26f,2.0f,75).shape(.02f,.1f).lift(.002f)),
    // Radar version of the MICA. Slightly fuller flame, trail in short dashes.
    MICA_EM(flash(F.DISC,.23f,4),
        plume(J.CONE,.065f,1.40f,0xffffff,0xffe0a6,0xff9c66).pulse(.06f,4.9f).vector(6),
        wake(W.RAGGED,0xe2e5ea,.38f).size(.27f,2.3f,90).shape(.03f,.42f).lift(.003f)),
    // PRD-276 vents through two canted nozzles beside the tail: twin flames, two woven trails.
    KH25(flash(F.DOUBLE,.37f,5),
        plume(J.TWIN,.072f,1.35f,0xfff2cc,0xffa23c,0xee5418).pulse(.09f,3.3f).phases(.25f,.55f),
        wake(W.BRAID,0xd6d1c7,.78f).size(.38f,3.0f,185).shape(.36f,.13f).lift(.008f)),
    // Turbojet cruise missile without a booster. A thin grey start cloud and a hot shimmer.
    KH69(flash(F.SOFT,.18f,5),
        plume(J.HAZE,.092f,1.55f,0xffdcb0,0xb99a7c,0x5a5048).pulse(.05f,2.8f),
        wake(W.RAGGED,0xc6c4c0,.50f).size(.36f,2.7f,85).shape(.08f,.36f).lift(.011f)),
    // Large dual-mode motor of the Buk round: a wide bright bell, then a long sustainer and a dense column.
    M9317(flash(F.STAR,.74f,8),
        plume(J.BELL,.165f,2.75f,0xfff6d8,0xffad48,0xff6420).pulse(.08f,2.6f).phases(.34f,.62f),
        wake(W.ROLL,0xdad6cd,.92f).size(.74f,3.6f,250).shape(.24f,.10f).lift(.009f)),
    // The booster of the Pantsir round burns for under two seconds. The slim second stage coasts.
    E57E6(flash(F.DOUBLE,.44f,4),
        plume(J.CONE,.082f,2.30f,0xfffbe6,0xffc65c,0xff7a2c).pulse(.12f,5.0f),
        wake(W.HELIX,0xe6e4dd,.70f).size(.34f,2.9f,130).shape(.16f,.30f).lift(.006f)),
    // The Tor round is thrown out of its cell first and lights up above the vehicle.
    M9338(flash(F.BLOOM,.40f,5),
        plume(J.CONE,.078f,1.85f,0xfff8de,0xffbb58,0xff7630).pulse(.09f,4.1f).phases(.40f,.60f).vector(5),
        wake(W.PUFF,0xdedbd3,.74f).size(.40f,2.8f,140).shape(.12f,.24f).lift(.007f));

    enum F { PIN, DISC, STAR, BLOOM, DOUBLE, SOFT }
    /** RAM and BOOSTED start as solid boosters and change to their cruise colours afterwards. */
    enum J { NEEDLE, CONE, CELLS, BELL, TWIN, RAM, BOOSTED, HAZE }
    enum W { THREAD, RIBBON, WAVY, HELIX, BRAID, ROLL, PUFF, RAGGED }

    static final class Plume {
        final J jet;
        final float radius,length;
        final int core,body,edge;
        float pulse,rate,boost=1,sustain=1,vector,steady;
        int cells=1,cruiseCore,cruiseBody;
        Plume(J jet,float radius,float length,int core,int body,int edge){
            this.jet=jet;this.radius=radius;this.length=length;this.core=core;this.body=body;this.edge=edge;
        }
        Plume pulse(float depth,float rate){pulse=depth;this.rate=rate;return this;}
        /** Share of the burn at full thrust, and the flame size of the sustainer after it. */
        Plume phases(float boost,float sustain){this.boost=boost;this.sustain=sustain;return this;}
        Plume vector(float degrees){vector=degrees;return this;}
        Plume cells(int count){cells=count;return this;}
        Plume cruise(int core,int body,float size){cruiseCore=core;cruiseBody=body;steady=size;return this;}
    }
    static final class Wake {
        final W pattern;
        final int rgb;
        final float opacity;
        float size,swell,linger,amplitude,pitch,lift,after;
        Wake(W pattern,int rgb,float opacity){this.pattern=pattern;this.rgb=rgb;this.opacity=opacity;}
        Wake size(float size,float swell,float linger){this.size=size;this.swell=swell;this.linger=linger;return this;}
        /** Radius of the winding in blocks and its turns per block. */
        Wake shape(float amplitude,float pitch){this.amplitude=amplitude;this.pitch=pitch;return this;}
        Wake lift(float lift){this.lift=lift;return this;}
        /** Trail left by an air-breathing engine once the booster is out. */
        Wake after(float opacity){after=opacity;return this;}
    }
    record Flash(F kind,float size,int duration){}
    private static Flash flash(F kind,float size,int duration){return new Flash(kind,size,duration);}
    private static Plume plume(J jet,float radius,float length,int core,int body,int edge){return new Plume(jet,radius,length,core,body,edge);}
    private static Wake wake(W pattern,int rgb,float opacity){return new Wake(pattern,rgb,opacity);}

    final Flash flash;
    final Plume plume;
    final Wake wake;
    MotorStyle(Flash flash,Plume plume,Wake wake){this.flash=flash;this.plume=plume;this.wake=wake;}

    private static final MotorStyle[] styles=new MotorStyle[Weapon.values().length];
    static {
        for(var s:values())styles[Weapon.valueOf(s.name()).ordinal()]=s;
    }
    static MotorStyle of(Weapon w){return styles[w.ordinal()];} // null for the unpowered bomb

    boolean turbojet(){return plume.jet==J.HAZE;}
    private static float smooth(float x){x=Math.clamp(x,0f,1f);return x*x*(3-2*x);}

    /** Flame size: 1 at full thrust, less on the sustainer, 0 without a visible flame. */
    float flame(float t,int burn){
        if(t<=0||turbojet())return 0;
        float light=smooth(t/.65f),end=smooth((burn-t)/7);
        float full=plume.boost*burn,level=1-(1-plume.sustain)*smooth((t-full)/6);
        return light*end*level;
    }
    /** Ramjet or turbojet phase that takes over from the booster, 0..1. */
    float cruise(float t,int burn){
        return switch(plume.jet){
            case HAZE -> smooth(t/8);
            case RAM,BOOSTED -> smooth((t-burn+9)/9);
            default -> 0;
        };
    }
    /** Opacity of the smoke column at this moment of the burn. */
    float trail(int t,int burn){
        if(t<0)return 0;
        float body=Math.clamp((burn+6-t)/12f,0f,1f);
        if(turbojet())return wake.opacity*Math.clamp(1-t/(burn*.75f),0f,1f);
        if(plume.boost<1&&t>plume.boost*burn)body*=.45f+.55f*plume.sustain;
        return Math.max(wake.opacity*body,wake.after);
    }
}
