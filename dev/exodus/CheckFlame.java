import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Check rendered pixels, not the existence of a renderer. The first shot is framed
 * behind the caster and the crossing shot passes above the previous ground fire. */
public class CheckFlame {
    public static void main(String[] args) throws Exception {
        int failures = 0;
        for (String shot : new String[]{"flight", "side", "cancelled", "first", "sea"}) {
            var image = ImageIO.read(Path.of(args[0], shot + ".png").toFile());
            int w = image.getWidth(), h = image.getHeight();
            boolean upper = shot.equals("side") || shot.equals("flight");
            int height = upper ? h * 49 / 100 : h * 78 / 100;
            int hot = 0, orange = 0;
            for (int y = h / 5; y < height; y++) for (int x = w / 12; x < w * 5 / 6; x++) {
                int rgb = image.getRGB(x, y);
                int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                if (r > 235 && g > 218 && b > 165) hot++;
                if (r > 205 && g < 167 && b < 92) orange++;
            }
            boolean ok = switch (shot) {
                case "flight", "side" -> hot > w * h / 1000 && orange > w * h / 1200;
                case "first" -> hot + orange > w * h / 1000;
                case "sea" -> orange > w * h / 500;
                default -> hot + orange < w * h / 2000;
            };
            System.out.printf("%s %s white-hot=%d orange=%d%n", ok ? "PASS" : "FAIL", shot, hot, orange);
            if (!ok) failures++;
        }
        if (failures != 0) throw new AssertionError("Missing hot core or orange mantle, or residual fire after cancel");
    }
}
