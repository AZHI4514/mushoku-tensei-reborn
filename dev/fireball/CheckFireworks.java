import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Sample rendered pixels at the actual receipt times, independent of camera frame rate. */
public class CheckFireworks {
    private static Path run;
    private record Pixels(int pink, int cyan, int gold, int rim, int left, int right, int covered, int whiteCore, int turquoise) {}

    private static Pixels sample(int tick) throws Exception {
        var file = run.resolve("tick-" + tick + ".png");
        if (!Files.exists(file)) throw new AssertionError("Missing sky frame " + tick);
        var im = ImageIO.read(file.toFile());
        int w = im.getWidth(), h = im.getHeight();
        int pink = 0, cyan = 0, gold = 0, rim = 0, left = 0, right = 0, covered = 0;
        int whiteCore = 0, turquoise = 0;
        for (int y = h / 12; y < h * 11 / 12; ++y) for (int x = w / 6; x < w * 5 / 6; ++x) {
            int rgb = im.getRGB(x, y);
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            int dx = x - w / 2, dy = y - h / 2;
            if (Math.abs(dx) < 22 && Math.abs(dy) < 22 && r > 195 && g > 215 && b > 215) ++whiteCore;
            if (dx * dx + dy * dy < 60 * 60 && r + 30 < g && g > 195 && b > 190) ++turquoise;
            if (r > 165 && g > 95 && b + 40 < g) ++gold;
            if (g > 160 && b > 160 && r + 30 < g) ++cyan;
            if (r > 142 && b > 125 && r > g + 42 && b > g + 30) {
                ++pink;
                if (Math.hypot(x - w / 2, y - h / 2) > .18 * h) ++rim;
                if (x < w / 2 - 60) ++left;
                if (x > w / 2 + 60) ++right;
                if (x < w / 2 - 120 && y > h / 3 && y < h * 2 / 3) ++covered;
            }
        }
        var data = new Pixels(pink, cyan, gold, rim, left, right, covered, whiteCore, turquoise);
        System.out.println(tick + " " + data);
        return data;
    }

    private static void require(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        run = Path.of(args[0]);
        var ticks = Files.readAllLines(run.resolve("samples.txt")).stream()
                .filter(line -> line.startsWith("burst ")).mapToInt(line -> Integer.parseInt(line.split(" ")[1])).toArray();
        boolean coreOnly = args[1].equals("core");
        require(ticks.length == (coreOnly ? 1 : 5), "Wrong number of sky shots");
        var warm = sample(ticks[0] + 2);
        var flash = sample(ticks[0] + 6);
        require(flash.whiteCore > 450 && flash.turquoise > 1400,
                "Cyan-white Fireball core obscured by overlapping trails");
        if (coreOnly) return;
        var open = sample(ticks[0] + 16);
        var fade = sample(ticks[0] + 33);
        var gone = sample(ticks[0] + 50);
        require(warm.gold > 50 && flash.cyan > 200, "Missing gold to cyan transition");
        require(open.pink > 400 && open.rim > 150 && open.gold > 50 && open.cyan > 50,
                "First-person burst needs a multicolour outer shell");
        require(fade.pink < open.pink && gone.pink < 10, "Firework did not fade");
        require(sample(ticks[1] + 16).pink > 300, "Missing third-person bloom");
        var pair = sample(ticks[3] + 11);
        require(pair.left > 40 && pair.right > 100, "Overlapping bursts replaced one another");
        var roof = sample(ticks[4] + 16);
        require(roof.right > 50 && roof.covered < 10, "Daylight burst missing or visible through wood");
        System.out.println("PASS gold, cyan, pink, fading, third person, overlap and daylight occlusion");
    }
}
