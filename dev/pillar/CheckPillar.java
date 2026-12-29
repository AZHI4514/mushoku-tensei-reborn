import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Check the fixed 1280x720 view, including pixels outside the cow and crosshair. */
class CheckPillar {
    private interface Pixel {
        boolean matches(int r, int g, int b);
    }

    private static final Pixel STONE = (r, g, b) -> r < 63 && g < 72 && b < 90;
    private static final Pixel SAND = (r, g, b) -> r > g && g > b && r - b > 12;
    private static final Pixel BLUE = (r, g, b) -> g - r > 30 && g > 170 && b > 185;
    // The ground marker is much dimmer than the airborne rings against the evening grass.
    private static final Pixel AIM = (r, g, b) -> g - r > 30 && b - r > 40 && b > 85 && g > 75;

    private record Frame(BufferedImage image) {
        int count(int top, int bottom, int gap, Pixel pixel) {
            int count = 0;
            for (int x = 475; x < 805; x++) for (int y = top; y < bottom; y++) {
                if (Math.abs(x - 640) < gap) continue;
                int rgb = image.getRGB(x, y);
                if (pixel.matches(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255)) count++;
            }
            return count;
        }
    }

    private static Frame read(Path run, String name) throws Exception {
        BufferedImage image = ImageIO.read(run.resolve(name + ".png").toFile());
        if (image.getWidth() != 1280 || image.getHeight() != 720) throw new AssertionError("Unexpected capture size");
        return new Frame(image);
    }

    private static void formation(Path run) throws Exception {
        Frame floating = read(run, "floating"), forming = read(run, "forming"), ready = read(run, "ready");
        Frame observerForming = read(run, "observer-forming"), observer = read(run, "observer");
        Frame fall = read(run, "fall");
        int ground = fall.count(490, 555, 18, AIM), air = 0;
        for (Frame frame : new Frame[]{floating, forming, ready, observerForming, observer}) {
            ground += frame.count(490, 555, 18, AIM);
            air += frame.count(55, 305, 0, BLUE);
        }
        if (ground > 12 || air > 30)
            throw new AssertionError("Blue rings before impact: ground=" + ground + " air=" + air);
        System.out.println("Pre-impact blue pixels: ground=" + ground + " air=" + air);

        // Outside the finished silhouette, both materials must be visible and then drawn in.
        for (Frame frame : new Frame[]{floating, forming, observerForming}) {
            int chips = frame.count(55, 305, 60, STONE);
            int dust = frame.count(55, 305, 50, SAND);
            if (chips < 100 || dust < 100)
                throw new AssertionError("Missing floating pieces: chips=" + chips + " dust=" + dust);
            System.out.println("Outer stone and sand: " + chips + "/" + dust);
        }
        int start = floating.count(145, 255, 0, STONE);
        int grown = ready.count(110, 280, 0, STONE);
        int drop = fall.count(280, 430, 0, STONE);
        if (grown < start * 1.4 || grown < 4000 || ready.count(55, 305, 60, STONE) > 100
                || observer.count(110, 280, 0, STONE) < 3500 || drop < 3200
                || fall.count(55, 260, 0, STONE) > 1000 || fall.count(55, 260, 0, SAND) > 40)
            throw new AssertionError("Missing growth or drop: " + start + "/" + grown + "/" + drop);
        int roof = read(run, "roof").count(305, 430, 40, BLUE);
        if (roof < 100 || read(run, "before-roof").count(305, 430, 40, BLUE) > 40)
            throw new AssertionError("Missing impact above the glass: " + roof);
        System.out.println("Growth, descent and glass: " + start + "/" + grown + "/" + drop + "/" + roof);
    }

    public static void main(String[] args) throws Exception {
        Path run = Path.of(args[0]);
        int impact = read(run, "impact").count(430, 580, 40, BLUE);
        int after = read(run, "after").count(430, 580, 40, BLUE);
        if (impact < 150 || after >= 40)
            throw new AssertionError("Low-angle impact front missing or stuck: impact=" + impact + " after=" + after);
        if (args.length == 1) formation(run);
        System.out.println("PASS low-angle front: " + impact + " pixels, after=" + after);
    }
}
