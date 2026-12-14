package flightblocks;

/** World time of an already-created visual prop, including after reload. */
final class SceneTime {
    static final int LIMIT = 1200;
    static long start(String marker, long now, long fallback) {
        if(marker!=null && marker.startsWith("flightblocks/")){
            try {
                long t=Long.parseLong(marker.substring(marker.lastIndexOf('/')+1));
                if(t>=0 && t<=now)return t;
            } catch(NumberFormatException ignored){}
        }
        return Math.max(0,Math.min(now,fallback));
    }
    static boolean expired(long now,long start) {
        return now>=start && now-start>=LIMIT;
    }
}
