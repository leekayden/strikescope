import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import javax.swing.JOptionPane;
import javax.swing.UIManager;

/**
 * Design tokens and message-dialog conventions — one source for type sizes,
 * the muted text colour and dialogs, so every screen reads native to its
 * FlatLaf look. The reasoning lives in UI-UX-PLAN.md (§4 text rules, §7
 * phases). Rules referenced below are the plan's numbered text rules.
 *
 * Type scale — five tokens, replacing the nine ad-hoc sizes the app used:
 *   CAPTION 11 — chart annotations, tick labels, small captions
 *   MINOR   12 — banners and other secondary inline text
 *   BODY    13 — default UI text (the FlatLaf defaultFont size)
 *   TITLE   14 — the map title and the selected-month readout
 *   DISPLAY 30 — the risk gauge number
 */
final class Ui {

    private Ui() { }

    static final int CAPTION = 11, MINOR = 12, BODY = 13, TITLE = 14, DISPLAY = 30;

    /** Aviation amber for the demo banner — a deliberate fixed warning colour,
     * kept out of theme derivation so it reads the same on every theme. */
    static final Color AMBER = new Color(255, 179, 0);
    static final Color AMBER_TEXT = new Color(40, 30, 0);

    /** Base UI font: the look-and-feel's defaultFont (FlatLaf sets it). */
    static Font base() {
        Font f = UIManager.getFont("defaultFont");
        return f != null ? f : new Font(Font.SANS_SERIF, Font.PLAIN, BODY);
    }

    static Font font(int size, int style) {
        return base().deriveFont(style, (float) size);
    }

    /** Secondary text: the foreground blended towards the panel background,
     * so it adapts to light and dark themes alike (Charts.UIManager2.sub()
     * uses the same blend for painted charts). */
    static Color muted() {
        Color fg = UIManager.getColor("Label.foreground");
        Color bg = UIManager.getColor("Panel.background");
        if (fg == null || bg == null) return new Color(150, 160, 175);
        return Charts.blend(fg, bg, 0.45);
    }

    /** The muted colour as an HTML hex string, for the handful of inline
     * <span style=…> uses in HTML labels. */
    static String mutedHex() {
        Color c = muted();
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }

    /** Windows pins Segoe UI (the design font). macOS and Linux keep the
     * look-and-feel's own per-platform default, which is already correct. */
    static String uiFontName() {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        return os.contains("win") ? "Segoe UI" : null;
    }

    /**
     * The app's whole vocabulary is English (screens, chart labels, month
     * names). Formatting follows: without this pin, the session locale leaks
     * in — Russian day abbreviations next to English month names, and
     * "2 018"/"0,51" number grouping that matches nothing else. Every entry
     * point (StrikeScopeApp.main, tools/Shot.java) calls this first.
     */
    static void pinSessionLocale() {
        java.util.Locale.setDefault(java.util.Locale.ENGLISH);
    }

    /** Monospace face for the briefing pane, per platform. */
    static String monoName() {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        if (os.contains("win")) return "Consolas";
        if (os.contains("mac")) return "Menlo";
        return Font.MONOSPACED;
    }

    /** Error dialog: titled, closes with Close — never OK, which implies the
     * problem is OK (rule 16). The message states what happened and, where
     * known, why (rule 17); raw exception class names stay out. */
    static void error(Component parent, String title, String message) {
        option(parent, title, message, JOptionPane.ERROR_MESSAGE);
    }

    static void info(Component parent, String title, String message) {
        option(parent, title, message, JOptionPane.INFORMATION_MESSAGE);
    }

    /** Info dialog whose message is a component (e.g. a scrollable text pane). */
    static void info(Component parent, String title, javax.swing.JComponent content) {
        JOptionPane.showOptionDialog(parent, content, title,
                JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,
                null, new Object[] { "Close" }, "Close");
    }

    private static void option(Component parent, String title, String message, int kind) {
        JOptionPane.showOptionDialog(parent, message, title,
                JOptionPane.DEFAULT_OPTION, kind, null, new Object[] { "Close" }, "Close");
    }

    /** Wraps plain HTML body text to a fixed pixel width for dialogs. */
    static String wrapped(String body, int widthPx) {
        return "<html><body style='width:" + widthPx + "px'>" + body + "</body></html>";
    }
}
