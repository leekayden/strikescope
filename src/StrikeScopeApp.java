import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * StrikeScope - Bird Strike Risk Explorer for aviation students.
 *
 * Built on the FAA National Wildlife Strike Database (wildlife.faa.gov).
 * Student project, AY2026/27.
 */
public final class StrikeScopeApp {

    public static void main(String[] args) {
        // First statement on purpose: a missing class or a broken jar fails
        // before any UI exists, and that is when the log matters most.
        // Any uncaught exception (incl. on the Event Dispatch Thread) lands in
        // strikescope-error.log next to the app instead of vanishing silently.
        // Deliberately not the working directory: a launcher started from a
        // network share cannot hold a valid one, and that is exactly the case
        // where the log is the only evidence there is.
        Thread.setDefaultUncaughtExceptionHandler(StrikeScopeApp::logError);

        Ui.pinSessionLocale();

        // Headless self-test: java StrikeScopeApp --selftest
        for (String a : args) {
            if ("--selftest".equals(a)) {
                selfTest();
                return;
            }
        }

        // A staged update from a previous session? Swap it in and relaunch
        // silently before any UI appears.
        if (UpdateManager.applyPendingBeforeUi()) {
            return;
        }

        String uiFont = Ui.uiFontName();          // Windows: Segoe UI; elsewhere the
        if (uiFont != null) {                     // look-and-feel's own default is right
            UIManager.put("defaultFont", new javax.swing.plaf.FontUIResource(uiFont, 0, 13));
        }
        com.formdev.flatlaf.FlatDarkLaf.setup();
        UIManager.put("TitlePane.unifiedBackground", Boolean.TRUE);

        SwingUtilities.invokeLater(() -> new MainFrame().setVisible(true));

        // Silent self-update: checks GitHub Releases now and every 6 h.
        UpdateManager.backgroundCheck();
    }

    /** Appends one uncaught exception to strikescope-error.log, never throws. */
    private static void logError(Thread thread, Throwable error) {
        try {
            java.io.StringWriter sw = new java.io.StringWriter();
            error.printStackTrace(new java.io.PrintWriter(sw));
            String entry = java.time.LocalDateTime.now() + " [" + thread.getName() + "]\n"
                    + sw + "\n\n";
            try {
                append(UpdateManager.appLog("strikescope-error.log"), entry);
            } catch (java.io.IOException nextToAppNotWritable) {
                append(java.nio.file.Path.of("strikescope-error.log"), entry);
            }
        } catch (Exception ignore) { }
    }

    private static void append(java.nio.file.Path file, String entry) throws java.io.IOException {
        java.nio.file.Files.writeString(file, entry,
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
    }

    /** Non-GUI sanity check: data -> model -> validation pipeline. */
    private static void selfTest() {
        System.out.println("StrikeScope self-test");
        StrikeData data = DemoData.generate();
        System.out.println("demo rows: " + data.size() + ", airports: " + data.airportIds());
        RiskModel.Validation v = RiskModel.validate(data.recordsFor("KDEN"), 2018);
        System.out.printf("validation: top10%%=%.1f%% top20%%=%.1f%% r=%.3f%n",
                v.capture10() * 100, v.capture20() * 100, v.correlation());

        // Risk map: the state outlines, the projection and the dot layer must all
        // survive one headless paint. A broken outline table or a projection that
        // divides by zero shows up here instead of on a blank screen.
        AppContext mapCtx = new AppContext();
        mapCtx.set(data);
        MapPanel map = new MapPanel(mapCtx, id -> { });
        map.setSize(900, 560);
        map.refresh();
        map.doLayout();
        java.awt.image.BufferedImage shot = new java.awt.image.BufferedImage(
                900, 560, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = shot.createGraphics();
        map.paint(g);
        g.dispose();
        int coloured = 0;
        for (int y = 0; y < shot.getHeight(); y += 2) {
            for (int x = 0; x < shot.getWidth(); x += 2) {
                int rgb = shot.getRGB(x, y);
                int r = (rgb >> 16) & 255, gg = (rgb >> 8) & 255, b = rgb & 255;
                if (Math.max(r, Math.max(gg, b)) - Math.min(r, Math.min(gg, b)) > 45) coloured++;
            }
        }
        System.out.println("risk map: " + MapPanel.buildMarkers(data).size()
                + " airports placed, " + UsMapData.STATES.length + " state outlines, "
                + coloured + " coloured pixels rendered");
        if (coloured < 100) throw new IllegalStateException("risk map rendered nothing");

        // Month slider path: select July (slider index 7) and paint again. The
        // second paint exercises the month-value binning and the profile
        // playhead; a broken month path shows up here as an exception.
        map.selectMonth(7);
        java.awt.Graphics2D g2 = shot.createGraphics();
        map.paint(g2);
        g2.dispose();
        System.out.println("SELFTEST OK");
    }
}
