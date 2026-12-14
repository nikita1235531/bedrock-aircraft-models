package flightblocks;

final class HazeWave {
    private HazeWave() {}
    static float envelope(float along, float across) {
        float edge=1-across*across;
        return 4*along*(1-along)*edge*edge;
    }
    static float wave(float along,float across,float time) {
        return (float)(.65*Math.sin(22*along+5*across-.64*time)
                     + .35*Math.sin(33*along-9*across-.93*time));
    }
}
