package flightblocks;

/** One radio channel. A new missile warning takes precedence over advisory repeats. */
final class FlightAlerts {
    private int busy,threatDelay,heatDelay,loadDelay;
    private boolean repeat;
    void reset(){busy=threatDelay=heatDelay=loadDelay=0;repeat=false;}
    boolean speaking(){return busy>0;}
    String tick(boolean incoming,boolean infrared,boolean hot,boolean loaded){
        if(busy>0)busy--;
        if(threatDelay>0)threatDelay--;
        if(heatDelay>0)heatDelay--;
        if(loadDelay>0)loadDelay--;
        if(!incoming)repeat=false;
        if(incoming&&threatDelay==0){
            String cue=repeat&&infrared?"radio_decoy":"radio_threat";
            repeat=true;
            busy=42;threatDelay=56;
            return cue;
        }
        if(incoming||busy>0)return null;
        if(hot&&heatDelay==0){busy=28;heatDelay=110;return "radio_overheat";}
        if(loaded&&loadDelay==0){busy=32;loadDelay=100;return "radio_g_limit";}
        return null;
    }
}
