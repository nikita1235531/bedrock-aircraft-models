package flightblocks;

/** One radio channel. A new missile warning takes precedence over advisory repeats. */
final class FlightAlerts {
    private int busy,threatDelay,trackDelay,loadDelay;
    private boolean repeat;
    void reset(){busy=threatDelay=trackDelay=loadDelay=0;repeat=false;}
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
