package flightblocks;

public final class MapPinCheck {
    public static void main(String[] args) {
        assert MapPin.parse("256 -256").equals(new MapPin(256, -256));
        assert MapPin.parse("257 -257").equals(new MapPin(257, -257));
        var pending=MapPin.fields("-144"," ","51");
        assert pending.equals(new MapPin(-144,51));
        assert pending.matches(22,22,-144,51);
        assert !pending.matches(23,22,-144,51); // Replaced or cleared.
        assert !pending.matches(22,22,144,51);
        for(int y:new int[]{-64,0,319}){
            MapPin explicit=MapPin.fields("-144",String.valueOf(y),"51");
            assert explicit.y()==y && !explicit.matches(22,22,-144,51);
        }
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
