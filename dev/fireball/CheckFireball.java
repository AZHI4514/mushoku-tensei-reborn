import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

/** Compare actual rendered colours and the sub-tick centres used by the model and volume. */
public class CheckFireball {
    public static void main(String[] args) throws Exception {
        var directory = Path.of(args[0]);
        var names = Boolean.parseBoolean(args[1]) ? List.of("side")
                : List.of("first", "third", "cancelled", "flight", "shortened", "silent", "impact", "side", "after");
        int failures = 0;
        for (var name : names) {
            var image = ImageIO.read(directory.resolve(name + ".png").toFile());
            int w = image.getWidth(), h = image.getHeight();
            int core = 0, edge = 0, centre = 0;
            for (int y = h / 4; y < h * 3 / 4; y++) for (int x = w / 4; x < w * 4 / 5; x++) {
                int rgb = image.getRGB(x, y);
                int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                boolean white = r > 237 && g >= 227 && b >= 156 && r > b + 10;
                boolean orange = r >= 205 && g < 176 && b < 92;
                if (white) core++;
                if (orange) edge++;
                if ((white || orange) && Math.abs(x - w / 2) < 18 && Math.abs(y - h / 2) < 18) centre++;
            }
            boolean ok = switch (name) {
                case "cancelled", "after" -> core + edge < 110;
                case "first" -> core > 150 && edge > 50 && centre < 30;
                case "third" -> core > 60 && edge > 30;
                case "side" -> core > 20 && edge > 65;
                default -> core > 10 && edge > 20;
            };
            System.out.printf("%s %s white-hot=%d orange=%d reticle=%d%n", ok ? "PASS" : "FAIL", name, core, edge, centre);
            if (!ok) ++failures;
        }
        int moving = 0, count = 0;
        for (var row : Files.readAllLines(directory.resolve("samples.txt"))) {
            if (!row.endsWith(" side")) continue;
            ++count;
            double server = Double.parseDouble(row.substring(row.indexOf('(') + 1, row.indexOf(',')));
            int start = row.indexOf("centre=(") + "centre=(".length();
            double rendered = Double.parseDouble(row.substring(start, row.indexOf(',', start)));
            // The side shot travels towards negative X at one block per server tick.
            if (rendered > server + .001 && rendered < server + .999) ++moving;
        }
        System.out.println((moving > 0 ? "PASS" : "FAIL") + " crossing interpolated=" + moving + "/" + count);
        if (failures > 0 || moving == 0) throw new AssertionError("Fireball visual regression");
    }
}
