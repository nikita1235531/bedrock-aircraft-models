package flightblocks;

/** The preview always uses the close mesh. Preserve structural parts at every range. */
enum AircraftLod {
    CLOSE, MEDIUM, FAR;

    static AircraftLod at(double distanceSquared) {
        return distanceSquared < 48*48 ? CLOSE : distanceSquared < 128*128 ? MEDIUM : FAR;
    }

    boolean visible(String name,int material) {
        if(this==CLOSE)return true;
        if(material==2||name.startsWith("detail_vents_")||name.startsWith("fine_")
                ||name.contains("panel")||name.contains("console")||name.startsWith("instrument_"))return false;
        if(this==MEDIUM)return true;
        return !(name.startsWith("pilot_seat")||name.startsWith("inner_")||name.startsWith("detail_")||name.startsWith("seat_")||name.startsWith("move_fb_pedal")
                ||name.startsWith("move_fb_stick")||name.startsWith("move_fb_power")
                ||name.startsWith("move_fb_switch")||name.startsWith("move_fb_louvre_")
                ||name.startsWith("move_fb_scar")||name.startsWith("nav_lens_")
                ||name.startsWith("hud_frame")||name.startsWith("move_fb_dials"));
    }
}
