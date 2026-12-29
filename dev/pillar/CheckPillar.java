import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Check the fixed 1280x720 view, including pixels outside the cow and crosshair. */
class CheckPillar {
    private static int count(Path run, String name, int top, int bottom, int gap, boolean light) throws Exception {
        BufferedImage frame = ImageIO.read(run.resolve(name + ".png").toFile());
        if (frame.getWidth() != 1280 || frame.getHeight() != 720) throw new AssertionError("Unexpected capture size");
        int count = 0;
        for (int x = 475; x < 805; x++) for (int y = top; y < bottom; y++) {
            if (Math.abs(x - 640) < gap) continue;
            int rgb = frame.getRGB(x, y);
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            if (light ? g - r > 30 && g > 170 && b > 185 : r < 63 && g < 72 && b < 90) count++;
        }
        return count;
    }

    public static void main(String[] args) throws Exception {
        Path run = Path.of(args[0]);
        int impact = count(run, "impact", 430, 580, 40, true);
        int after = count(run, "after", 430, 580, 40, true);
        if (impact < 150 || after >= 40)
            throw new AssertionError("Low-angle impact front missing or stuck: impact=" + impact + " after=" + after);
        if (args.length == 1) {
            int forming = count(run, "forming", 110, 280, 0, false);
            int ready = count(run, "ready", 110, 280, 0, false);
            int fall = count(run, "fall", 280, 430, 0, false);
            int roof = count(run, "roof", 305, 430, 40, true);
            if (forming < 500 || ready < forming * 1.4 || ready < 4000 || fall < 3200
                    || count(run, "fall", 110, 260, 0, false) > 1000)
                throw new AssertionError("Missing growth or drop: " + forming + "/" + ready + "/" + fall);
            if (roof < 100 || count(run, "observer", 110, 280, 0, true) < 200
                    || count(run, "before-roof", 305, 430, 40, true) > 40)
                throw new AssertionError("Missing observer view or impact above the glass: " + roof);
            System.out.println("Growth, descent and glass: " + forming + "/" + ready + "/" + fall + "/" + roof);
        }
        System.out.println("PASS low-angle front: " + impact + " pixels, after=" + after);
    }
}
