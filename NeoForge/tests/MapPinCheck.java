package flightblocks;

public final class MapPinCheck {
    public static void main(String[] args) {
        assert MapPin.parse("256 -256").equals(new MapPin(256, -256));
        assert MapPin.parse("257 -257").equals(new MapPin(257, -257));
        var distant = MapPin.parse(" 20000, 75, -41000 ");
        assert distant.equals(new MapPin(20000,75,-41000));
        assert distant.equals(MapPin.parse(distant.coordinates()));
        assert MapPin.parse("-30000000 29999999").equals(new MapPin(-30000000,29999999));
        for (String invalid : new String[]{"", "4", "4 5 6 7", "4.5 6", "30000000 0", "0 -30000001"}) {
            try {
                MapPin.parse(invalid);
                throw new AssertionError(invalid);
            } catch (IllegalArgumentException expected) {
                // Invalid input leaves the current map pin intact.
            }
        }
        System.out.println("Map pin coordinates OK");
    }
}
