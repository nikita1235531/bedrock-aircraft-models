package flightblocks;

public class StorePoseCheck {
    public static void main(String[] args) {
        for (int fps : new int[]{30,60,144}) {
            float last = 0;
            VisualTimeline timeline = new VisualTimeline();
            for (int i=0; i<=fps*4; i++) {
                float frame = i*20f/fps;
                float age = timeline.sample(500 + (double)frame, frame);
                float blend = StorePose.blend(age);
                assert blend >= last && blend <= 1;
                if (i == 0) assert blend == 0;
                if (age >= 16) assert blend == 1;
                assert blend - last <= 1.9f/fps;
                assert timeline.sample(500 + (double)frame, frame) == age;
                if (StormMotion.swing(age) > 0) assert StormMotion.tailScale(age) == 1;
                last = blend;
            }
        }
        System.out.println("Store pose, stage order and shared frame OK");
    }
}
