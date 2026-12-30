package flightblocks;

import java.util.Arrays;
import net.minecraft.util.Mth;

/**
 * Movements of a Pantsir or a Tor that only the eye needs: barrels that kick, a hull that sways on its springs, tubes that open and are
 * replaced, and the check of the drives after the radar comes on. Taken from films of the real vehicle.
 */
final class BatteryMotion {
    /** Ticks of the drive check: first the left block rises and sinks, the right one follows, the sight looks round. */
    static final int CHECK=74;
    static final int SLIDE=16;
    private final Vehicle v;
    private int firing,check=CHECK,covers=-1,wait;
    private boolean armed,known;
    private float calm=1,oldCalm=1;
    // Sway of the hull in degrees: nose up, right side down.
    private float nose,oldNose,side,oldSide,noseSpeed,sideSpeed,kick,oldKick;
    // Whip aerials lag behind the hull and swing for a while.
    private float bend,oldBend,lean,oldLean,bendSpeed,leanSpeed;
    private double pace;
    private final int[] fresh=new int[16];
    BatteryMotion(Vehicle v){this.v=v;}

    void shot(){
        firing=2;
        var rng=v.getRandom();
        push(.10f+.05f*rng.nextFloat(),(rng.nextFloat()-.5f)*.16f);
    }
    /** A round leaves. Returns its tube. */
    int launch(){
        if(covers<0)covers=v.rounds()+1;
        covers=Math.max(0,covers-1);
        wait=10;
        // The catapult of the Tor presses the hull down, the motor of the Pantsir round pushes it back.
        if(v.tor()){noseSpeed-=.30f;return covers;}
        kick=2.2f;
        push(1.0f,(covers%2==0?.35f:-.35f));
        return covers;
    }
    /** Recoil against the barrels, whatever way the turret faces. */
    private void push(float back,float across){
        double a=Math.toRadians(v.seenTurret);
        float c=(float)Math.cos(a),s=(float)Math.sin(a);
        noseSpeed+=back*c-across*s;sideSpeed+=-back*s-across*c;
    }
    void tick(){
        oldNose=nose;oldSide=side;oldCalm=calm;oldKick=kick;
        if(firing>0)firing--;
        // Springs of the truck, stiffer on its jacks.
        float hold=.16f+.10f*v.park;
        noseSpeed=(noseSpeed-nose*hold)*.80f;sideSpeed=(sideSpeed-side*hold)*.80f;
        nose=Mth.clamp(nose+noseSpeed,-3.5f,3.5f);side=Mth.clamp(side+sideSpeed,-3.5f,3.5f);
        kick*=.62f;
        oldBend=bend;oldLean=lean;
        double go=v.travel-v.previousTravel;
        bendSpeed=(bendSpeed-bend*.34f+(float)((go-pace)*26)-(nose-oldNose)*1.5f)*.90f;
        leanSpeed=(leanSpeed-lean*.34f-(side-oldSide)*1.5f+(float)net.minecraft.util.Mth.wrapDegrees(v.seenTurret-v.oldTurret)*.07f)*.90f;
        pace=go;
        bend=Mth.clamp(bend+bendSpeed,-16,16);lean=Mth.clamp(lean+leanSpeed,-16,16);
        boolean on=v.armed();
        if(on&&!armed&&known)check=0;
        if(!on)check=CHECK;
        armed=on;known=true;
        if(check<CHECK)check++;
        calm=Mth.approach(calm,v.target()>=0||firing>0?0:1,.2f);
        for(int i=0;i<fresh.length;i++)if(fresh[i]>0)fresh[i]--;
        // The count follows the event, the server confirms it a little later.
        int rounds=v.rounds();
        if(covers<0)covers=rounds;
        if(wait>0)wait--;
        else if(covers!=rounds){
            for(int i=covers;i<Math.min(rounds,fresh.length);i++)fresh[i]=v.tor()?SLIDE+10:SLIDE;
            covers=rounds;
        }
    }
    boolean closed(int tube){return tube<(covers<0?v.rounds():covers);}
    /** A new container of the Tor waits until the hatches stand open. */
    boolean waiting(int tube){return tube<fresh.length&&fresh[tube]>SLIDE;}
    float nose(float t){return Mth.lerp(t,oldNose,nose);}
    float side(float t){return Mth.lerp(t,oldSide,side);}
    /** Way of a barrel to the rear. The two of one gun fire in turn. */
    float recoil(int barrel,float t){
        if(firing==0)return 0;
        double f=(v.tickCount+t+barrel*.5)%1;
        return (float)(.17*(1-f)*(1-f));
    }
    /** Extra elevation of one block in degrees. */
    float lift(int block,float t){
        float shiver=firing>0?(float)Math.sin((v.tickCount+t)*2.9+block*1.7)*.28f:0;
        return shiver-Mth.lerp(t,oldKick,kick)+bump(check+t-1-block*22,48)*42*Mth.lerp(t,oldCalm,calm);
    }
    float look(float t){
        float f=(check+t-1)/CHECK;
        return check>=CHECK?0:(float)Math.sin(f*Math.PI*2)*38*bump(check+t-1,CHECK)*Mth.lerp(t,oldCalm,calm);
    }
    /** Swing of the aerials in the frame of the turret, degrees back and to the right. */
    float bend(float t){return Mth.lerp(t,oldBend,bend);}
    float lean(float t){return Mth.lerp(t,oldLean,lean);}
    /** Up and down again within so many ticks, slow at both ends. */
    static float bump(float at,float length){
        if(at<=0||at>=length)return 0;
        double s=Math.sin(Math.PI*at/length);
        return (float)(s*s);
    }
    /** Way of a new tube that is still behind its place. */
    float slide(int tube,float t){
        if(tube>=fresh.length||fresh[tube]==0)return 0;
        float f=Mth.clamp((fresh[tube]-t)/SLIDE,0,1);
        return (v.tor()?1.1f:2.4f)*f*f*(3-2*f);
    }
}
