package flightblocks;

/** Regression for the empty cursor case on the J map. Run with the client classpath. */
public final class HoverCheck {
    public static void main(String[] args) throws Exception {
        var method = FlightMap.class.getDeclaredMethod("storm", net.minecraft.world.entity.Entity.class);
        method.setAccessible(true);
        if (!Boolean.FALSE.equals(method.invoke(null, (Object) null))) {
            throw new AssertionError("An empty hover must not select a contact");
        }
        System.out.println("Empty hover OK");
    }
}
