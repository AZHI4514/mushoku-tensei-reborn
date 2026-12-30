import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Test actual fragments, including the blade silhouette and its depth against a solid screen. */
public class CheckSlice {
    // A completed chant used to go dark for two ticks before the first moving blade.
    // Locate the real launch from the sample stream instead of assuming a fixed network delay.
    private static void checkHandoff(Path root) throws Exception {
        int launch = -1;
        for (String row : Files.readAllLines(root.resolve("samples.txt"))) {
            int tick = Integer.parseInt(row.split(" ", 3)[1]);
            if (tick >= 200 && tick < 245 && row.contains("distance=")) {
                launch = tick;
                break;
            }
        }
        if (launch < 0) throw new AssertionError("No recorded full cast");
        for (int tick = launch; tick <= launch + 1; tick++) {
            var frame = ImageIO.read(root.resolve("tick-" + tick + ".png").toFile());
            int w = frame.getWidth(), h = frame.getHeight(), lit = 0;
            for (int y = h / 5; y < h * 4 / 5; y++) for (int x = w / 4; x < w * 4 / 5; x++) {
                int rgb = frame.getRGB(x, y);
                int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                if ((r > 235 && g > 210 && b > 154) || (r > 198 && g > 50 && g < 178 && b < 96)) lit++;
            }
            if (lit < w * h / 1000)
                throw new AssertionError("Flame Slice went dark on release at " + tick + ", lit=" + lit);
            System.out.println("PASS palm-to-blade handoff tick=" + tick + " lit=" + lit);
        }
    }

    public static void main(String[] args) throws Exception {
        int failures = 0;
        var root = Path.of(args[0]);
        if (args.length > 1 && Boolean.parseBoolean(args[1])) checkHandoff(root);
        for (String shot : new String[]{"cancelled", "first", "third", "flight", "third-flight", "silent",
                "impact", "side", "after", "covered"}) {
            var image = ImageIO.read(Path.of(args[0], shot + ".png").toFile());
            int w = image.getWidth(), h = image.getHeight();
            int hot = 0, orange = 0, left = w, right = 0;
            double xsum = 0, ysum = 0, xx = 0, xy = 0;
            for (int y = h / 12; y < h * 4 / 5; y++) for (int x = w / 12; x < w * 11 / 12; x++) {
                int rgb = image.getRGB(x, y);
                int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                if (r > 235 && g > 210 && b > 154) {
                    hot++;
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    xsum += x; ysum += y;
                    xx += x * x; xy += x * y;
                }
                if (r > 198 && g > 50 && g < 178 && b < 96) orange++;
            }
            // Fit the hot edge in screen pixels. At zero camera roll it should be horizontal.
            double slope = (hot * xy - xsum * ysum) / Math.max(1, hot * xx - xsum * xsum);
            boolean ok = switch (shot) {
                case "flight", "silent" -> hot > 350 && orange > 300 && right - left > w / 5 && Math.abs(slope) < .10;
                case "third-flight", "side" -> hot > 90 && orange > 100;
                case "first", "third", "impact" -> hot + orange > 140;
                default -> hot + orange < 95;
            };
            System.out.printf("%s %s white=%d orange=%d span=%d slope=%.3f%n", ok ? "PASS" : "FAIL",
                    shot, hot, orange, Math.max(0, right - left), slope);
            if (!ok) failures++;
        }
        if (failures != 0) throw new AssertionError("Missing horizontal hot edge, orange wake, cancellation or depth");
    }
}
