import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * Wrapper for a screen whose numbers come from the dataset. While no usable
 * data is loaded it hides the page and paints the flag an airliner display
 * shows for a failed source: one large red cross corner to corner, a small
 * NO DATA tag above it and a single line saying where the data comes from.
 *
 * Hiding the page (rather than painting over it) also takes every control on
 * it out of the click path, so nothing on a blank page can be pressed.
 */
final class DataGate extends JPanel {

    /** Display-flag red; bright enough to read on the dark and the light theme. */
    private static final Color FLAG_RED = new Color(255, 42, 42);

    private final JComponent page;
    private boolean unavailable;
    private String hint = "";

    DataGate(JComponent page) {
        super(new BorderLayout());
        this.page = page;
        setOpaque(true);
        add(page, BorderLayout.CENTER);
    }

    /**
     * Blanks the page and raises the cross, or brings the page back.
     *
     * @param unavailable true while the page has nothing to draw
     * @param hint        one sentence telling the reader where the data comes from
     */
    void setUnavailable(boolean unavailable, String hint) {
        String h = hint == null ? "" : hint;
        if (this.unavailable == unavailable && this.hint.equals(h)) return;
        this.unavailable = unavailable;
        this.hint = h;
        page.setVisible(!unavailable);
        if (unavailable) {
            getAccessibleContext().setAccessibleName("No data");
            getAccessibleContext().setAccessibleDescription(h);
        }
        revalidate();
        repaint();
    }

    /** True while the cross is shown. */
    boolean isUnavailable() { return unavailable; }

    @Override protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        if (!unavailable) return;

        Graphics2D g = (Graphics2D) g0.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight();
            if (w < 80 || h < 80) return;

            // The cross stops short of the true corners, like the flag on a
            // display unit: the panel edge stays visible around it.
            int inset = Math.max(16, Math.min(34, Math.min(w, h) / 18));
            float thick = Math.max(3f, Math.min(w, h) / 150f);

            // soft halo first, so the cross also reads on a light background
            g.setColor(new Color(FLAG_RED.getRed(), FLAG_RED.getGreen(), FLAG_RED.getBlue(), 40));
            g.setStroke(new BasicStroke(thick * 3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            drawCross(g, inset, w, h);
            g.setColor(FLAG_RED);
            g.setStroke(new BasicStroke(thick, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            drawCross(g, inset, w, h);

            drawTag(g, w);
            drawHint(g, w, h, inset);
        } finally {
            g.dispose();
        }
    }

    private static void drawCross(Graphics2D g, int inset, int w, int h) {
        g.draw(new Line2D.Double(inset, inset, w - inset, h - inset));
        g.draw(new Line2D.Double(w - inset, inset, inset, h - inset));
    }

    /** NO DATA, top centre, where the arms of the cross leave the corners free. */
    private void drawTag(Graphics2D g, int w) {
        Font base = baseFont();
        g.setFont(base.deriveFont(Font.BOLD, 16f));
        FontMetrics fm = g.getFontMetrics();
        String text = "NO DATA";
        int extra = 5;                                  // letter spacing in pixels
        int tw = spacedWidth(fm, text, extra);
        g.setColor(FLAG_RED);
        drawSpaced(g, text, (w - tw) / 2, fm.getAscent() + 22, extra);
    }

    /** One wrapped sentence at the bottom centre, clear of the lower arms. */
    private void drawHint(Graphics2D g, int w, int h, int inset) {
        if (hint.isBlank()) return;
        g.setFont(baseFont().deriveFont(Font.PLAIN, 13f));
        FontMetrics fm = g.getFontMetrics();
        // keep the text inside the triangle the lower arms leave free: a wide
        // line would otherwise run into the cross on a squarish window
        int maxWidth = Math.max(140, Math.min(700, (int) ((w - 2 * inset) * 0.62)));
        List<String> lines = wrap(hint, fm, maxWidth);
        if (lines.isEmpty()) return;

        g.setColor(Charts.blend(getForeground(), getBackground(), 0.32));
        int lead = fm.getHeight();
        int y = h - Math.max(18, inset - 4) - (lines.size() - 1) * lead;
        for (String line : lines) {
            g.drawString(line, (w - fm.stringWidth(line)) / 2, y);
            y += lead;
        }
    }

    private Font baseFont() {
        Font f = getFont();
        return f != null ? f : new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    }

    private static int spacedWidth(FontMetrics fm, String s, int extra) {
        int width = 0;
        for (int i = 0; i < s.length(); i++) {
            width += fm.charWidth(s.charAt(i));
            if (i < s.length() - 1) width += extra;
        }
        return width;
    }

    private static void drawSpaced(Graphics2D g, String s, int x, int y, int extra) {
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            g.drawString(ch, x, y);
            x += g.getFontMetrics().stringWidth(ch) + extra;
        }
    }

    /** Greedy word wrap; a word longer than the line is left to overflow. */
    private static List<String> wrap(String text, FontMetrics fm, int maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            if (word.isEmpty()) continue;
            String trial = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && fm.stringWidth(trial) > maxWidth) {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(trial);
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }
}