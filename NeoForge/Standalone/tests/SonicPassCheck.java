package flightblocks;

public class SonicPassCheck {
    public static void main(String[] args) {
        var pass = new SonicPass();
        assert !pass.update(3.2, 70, 2, false, true);
        assert pass.update(3.5, 70, 2, false, true);
        for (int i = 0; i < 80; i++)
            assert !pass.update(i % 2 == 0 ? 3.49 : 3.51, 30, -1, false, true);
        assert !pass.update(3, 10, 0, true, true);
        assert pass.update(4, 10, 0, true, true);
        assert SonicPass.delay(70) == 20;
        var incoming = new SonicPass();
        assert !incoming.update(5, 130, 4, false, true);
        assert incoming.update(5, 35, -.1, false, true);
        assert !incoming.update(5, 48, -1, false, true);
        assert !incoming.update(5, 0, 0, false, false);
    }
}
