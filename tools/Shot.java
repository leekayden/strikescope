import javax.imageio.ImageIO;
import javax.swing.UIManager;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Screenshot harness: renders every screen of the real MainFrame to PNGs so
 * UI changes are judged on rendered output, not memory. The judge for every
 * phase of the UI/UX plan (UI-UX-PLAN.md).
 *
 * Captures with java.awt.Robot from the frame VISIBLE on the primary screen —
 * deliberately not offscreen BufferedImage painting: offscreen paint
 * mis-measures HTML text runs at DPI scaling and shows bold-run overlaps that
 * no user ever sees (tools/HtmlProbe.java demonstrated this; the old
 * "Years pooled" collision was one such phantom).
 *
 * Compile + run (from the project root, Java 17+, a display attached):
 *   javac -encoding UTF-8 -cp "out;lib\flatlaf.jar" -d out src\*.java tools\Shot.java
 *   java  -cp "out;lib\flatlaf.jar" Shot .zwork\shots [FAA.xlsx]
 * At 150 % Windows scaling (checks the plan's DPI pass):
 *   java  -Dsun.java2d.uiScale=1.5 -cp "out;lib\flatlaf.jar" Shot .zwork\shots150 [FAA.xlsx]
 *
 * Every nav screen is captured twice — with no dataset (the DataGate crosses)
 * and with a dataset loaded (demo by default; pass an FAA .xlsx for real data) —
 * then the map at three slider positions.
 *
 * Pass --offscreen to paint to a BufferedImage instead (works headless and on
 * locked desktops). Known caveat: offscreen paint mis-measures HTML text runs
 * at DPI scaling, so bold text looks overlapped there — use offscreen shots
 * for layout and wording, on-screen shots for text metrics.
 */
public final class Shot {

    private static final String[] NAMES = {
            "dashboard", "explorer", "airports", "map", "profile", "validation",
            "data", "about"
    };

    public static void main(String[] args) throws Exception {
        boolean offscreen = false;
        java.util.List<String> a = new java.util.ArrayList<>();
        for (String s : args) {
            if ("--offscreen".equals(s)) offscreen = true;
            else a.add(s);
        }
        Path outDir = Path.of(a.get(0));
        Files.createDirectories(outDir);

        Ui.pinSessionLocale();              // same formatting rules as the app
        UIManager.put("defaultFont", new javax.swing.plaf.FontUIResource("Segoe UI", 0, 13));
        com.formdev.flatlaf.FlatDarkLaf.setup();
        UIManager.put("TitlePane.unifiedBackground", Boolean.TRUE);

        StrikeData data = null;
        if (a.size() > 1) {
            System.out.println("importing " + a.get(1) + " …");
            FaaCsvParser.ParseResult r = FaaCsvParser.parse(consumer ->
                    FaaXlsxReader.read(Path.of(a.get(1)), row -> consumer.row(row)));
            data = new StrikeData(r.records(), false);
            System.out.printf("real data: %,d records, %d airports%n",
                    r.records().size(), data.airportIds().size());
        }

        MainFrame frame = new MainFrame();
        frame.pack();                       // full recursive layout
        frame.setSize(1240, 820);
        frame.setLocation(0, 0);
        if (!offscreen) {                   // Robot sees the screen, not whatever
            frame.setAlwaysOnTop(true);     // window happens to sit at (0,0)
            frame.setVisible(true);
            frame.toFront();
        }

        // --- no dataset: Data & Import plus the six gated screens ------------
        for (int i = 0; i < NAMES.length; i++) {
            frame.selectScreen(i);
            shot(frame, outDir.resolve("01-nodata-" + NAMES[i] + ".png"), offscreen);
        }

        // --- with a dataset loaded -------------------------------------------
        if (data == null) {
            frame.loadDemoDataset();
            System.out.println("demo dataset loaded");
        } else {
            frame.loadExternalDataset(data);
        }
        for (int i = 0; i < NAMES.length; i++) {
            frame.selectScreen(i);
            shot(frame, outDir.resolve("02-data-" + NAMES[i] + ".png"), offscreen);
        }

        // --- the map month slider at three positions -------------------------
        frame.selectScreen(3);
        String[] monthNames = { "allyear", "july", "december" };
        int[] months = { 0, 7, 12 };        // 0 = All year, 7 = July, 12 = December
        for (int i = 0; i < months.length; i++) {
            frame.selectMonthForShot(months[i]);
            shot(frame, outDir.resolve("03-map-" + monthNames[i] + ".png"), offscreen);
        }

        frame.dispose();
        System.out.println("shots written to " + outDir.toAbsolutePath());
    }

    /** Captures the frame: Robot when on-screen, direct paint when offscreen. */
    private static void shot(MainFrame frame, Path out, boolean offscreen) throws Exception {
        if (offscreen) {
            var pane = frame.getContentPane();
            BufferedImage img = new BufferedImage(pane.getWidth(), pane.getHeight(),
                    BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = img.createGraphics();
            pane.paint(g);
            g.dispose();
            ImageIO.write(img, "png", out.toFile());
        } else {
            frame.toFront();                // stay on top of whatever else is open
            Thread.sleep(350);              // let the EDT paint the switched screen
            Rectangle b = frame.getBounds();
            BufferedImage img = new Robot().createScreenCapture(b);
            ImageIO.write(img, "png", out.toFile());
        }
        System.out.println("saved " + out.getFileName());
    }
}
