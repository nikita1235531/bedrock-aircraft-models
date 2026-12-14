package flightblocks;

public final class MapLightCheck {
    public static void main(String[] args) {
        for (int fps : new int[]{30,60,144}) {
            float last = 0;
            for (int i = 0; i < fps * 8; i++) {
                float age = i * 20f / fps;
                float light = VisualTimeline.light(age);
                assert light >= last && light <= 1;
                if (age <= StormMotion.END_FRAME) assert light == 0;
                if (age >= StormMotion.END_FRAME + 16) assert light == 1;
                last = light;
            }
        }
        assert VisualTimeline.light(250) == 1;
        System.out.println("Engine glow follows launch age even on a late first draw");
    }
}
