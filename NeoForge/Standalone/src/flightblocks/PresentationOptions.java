package flightblocks;

/** Local choices. Read once during client class initialization. */
final class PresentationOptions {
    static final int quality=Math.clamp(Integer.getInteger("flightblocks.quality",2),1,3);
    static final float aviation=Math.clamp(Integer.getInteger("flightblocks.aviation",100),0,100)*.01f;
    static final boolean shadows=!Boolean.getBoolean("flightblocks.noShadow");
}
