package flightblocks;

/** One radio channel. A new missile warning takes precedence over advisory repeats. */
final class FlightAlerts {
    static String engine(int variant){
        return FlightBlocks.IDS[variant==1?0:variant==3?2:variant];
    }
    static String engine(int variant,String cue){return engine(variant)+"_"+cue;}
    private int busy,threatDelay,trackDelay,loadDelay;
    private boolean repeat;
    void reset(){busy=threatDelay=trackDelay=loadDelay=0;repeat=false;}
    void reserve(int ticks){busy=Math.max(busy,ticks);}
    static float strain(float load,boolean airborne){
        return airborne?EngineLights.ease((Math.abs(load)-2.9f)/4.3f):0;
    }
    static String radio(int variant,String id){
        String pack=voice(variant);
        return id.startsWith("radio_")?pack+id.substring(6):id;
    }
    static String voice(int variant){
        return switch(variant){
            case FlightBlocks.F22,FlightBlocks.F16C->"us_";
            case FlightBlocks.RAFALE->"rafale_";
            case 1,3->"ua_";
            default->"ru_";
        };
    }
    boolean speaking(){return busy>0;}
    String tick(boolean incoming,boolean infrared,boolean tracked,boolean loaded){
        if(busy>0)busy--;
        if(threatDelay>0)threatDelay--;
        if(trackDelay>0)trackDelay--;
        if(loadDelay>0)loadDelay--;
        if(!incoming)repeat=false;
        if(incoming&&threatDelay==0){
            String cue=repeat&&infrared?"radio_decoy":"radio_threat";
            repeat=true;
            busy=46;threatDelay=56;
            return cue;
        }
        if(incoming||busy>0)return null;
        if(loaded&&loadDelay==0){busy=32;loadDelay=100;return "radio_g_limit";}
        if(tracked&&trackDelay==0){busy=28;trackDelay=110;return "radio_attack";}
        return null;
    }
}
