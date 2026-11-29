import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JToggleButton;
import javax.swing.UIManager;

/**
 * Risk Map: the contiguous United States with one dot per airport, coloured by
 * how much damaging activity that airport reported in the selected month.
 *
 * Everything is drawn with Java2D. The state outlines are compiled into
 * UsMapData (simplified from public-domain Natural Earth boundaries) and the
 * projection is an Albers equal-area conic, the usual frame for a US map.
 *
 * Colour and dot size use one set of classes taken from the data itself
 * (quartiles of the airports that recorded something), and every month is
 * graded on that same scale, so switching July to January shows the seasonal
 * change instead of re-normalising it away.
 */
final class MapPanel extends JPanel {

    /** What the dots are coloured by. */
    enum Metric {
        DAMAGING("damaging strikes", "Damaging strikes by airport"),
        ALL("all reported strikes", "Reported strikes by airport"),
        SHARE("damage share", "Damage share by airport");

        final String label;    // for sentences: "colour shows <label>"
        final String title;    // for the map heading

        Metric(String label, String title) {
            this.label = label;
            this.title = title;
        }
    }

    /** One airport: position plus strikes and damaged strikes per month. */
    static final class Marker {
        final String id;
        double lat, lon;                  // filled once, after the aggregation pass
        /** Strikes/damaged strikes for the years currently in the window, by month. */
        final int[] strikes = new int[12];
        final int[] damaged = new int[12];
        int total, damagedTotal;
        /** Running totals, cum[y][month] = strikes in that month from the first year to y. */
        int[][] cumStrikes, cumDamaged;

        Marker(String id) {
            this.id = id;
        }

        /**
         * Recomputes the month totals for the years firstYear..(firstYear+to), minus
         * everything before firstYear+from. Prefix sums make a slider drag O(12) per
         * airport instead of a pass over 359,000 records.
         */
        void window(int from, int to) {
            int[] endAll = cumStrikes[to], endHurt = cumDamaged[to];
            int[] baseAll = from > 0 ? cumStrikes[from - 1] : null;
            int[] baseHurt = from > 0 ? cumDamaged[from - 1] : null;
            total = 0;
            damagedTotal = 0;
            for (int m = 0; m < 12; m++) {
                strikes[m] = endAll[m] - (baseAll == null ? 0 : baseAll[m]);
                damaged[m] = endHurt[m] - (baseHurt == null ? 0 : baseHurt[m]);
                total += strikes[m];
                damagedTotal += damaged[m];
            }
        }

        /** Strikes, damaged strikes or damage share for one month (-1 = whole year). */
        double value(Metric metric, int month) {
            int all = month < 0 ? total : strikes[month];
            int hurt = month < 0 ? damagedTotal : damaged[month];
            return switch (metric) {
                case DAMAGING -> hurt;
                case ALL -> all;
                case SHARE -> all == 0 ? 0 : 100.0 * hurt / all;
            };
        }
    }

    private static final String[] MONTH_LABELS = new String[13];

    static {
        MONTH_LABELS[0] = "All year";
        for (int i = 0; i < 12; i++) MONTH_LABELS[i + 1] = RiskModel.MONTHS[i];
    }

    private final AppContext ctx;
    private final Consumer<String> openProfile;
    private final JComboBox<String> metricBox = new JComboBox<>(
            new String[] { "Damaging strikes", "All strikes", "Damage share" });
    private final JComboBox<String> minBox = new JComboBox<>(
            new String[] { "All airports", "10+ strikes", "50+ strikes", "250+ strikes" });
    private final JToggleButton playButton = new JToggleButton("Play");
    /** Slider index 0 = All year, 1..12 = January..December. */
    private final JSlider monthSlider = new JSlider(0, 12, 0);
    private final JLabel monthValueLabel = new JLabel("All year");
    /** One animation step per second: twelve months in twelve seconds. */
    private final javax.swing.Timer playTimer = new javax.swing.Timer(1000, e -> stepMonth());
    private final JLabel note = new JLabel(" ");
    private final MapView view = new MapView();

    private final JSlider yearSlider = new JSlider(1, 1, 1);
    private final JLabel windowLabel = new JLabel(" ");
    private final JLabel profileLabel = new JLabel(" ");
    private final Charts.VBars profile = new Charts.VBars();

    private StrikeData builtFor;                              // dataset the cache was built from
    private final List<Marker> airports = new ArrayList<>();   // every airport with a position
    private int month = -1;                                    // -1 = all months
    private int firstYear, lastYear, lastMonth;                // span of the loaded file
    private boolean sliderGuard;

    MapPanel(AppContext ctx, Consumer<String> openProfile) {
        this.ctx = ctx;
        this.openProfile = openProfile;
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(12, 14, 10, 14));

        JPanel months = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        months.add(new JLabel("Month:"));
        playButton.setFocusable(false);
        playButton.setEnabled(false);
        playButton.addActionListener(e -> togglePlay());
        months.add(playButton);
        monthSlider.setFocusable(false);
        monthSlider.setEnabled(false);
        monthSlider.setSnapToTicks(true);
        monthSlider.setMajorTickSpacing(1);
        monthSlider.setPaintTicks(true);
        monthSlider.setPaintLabels(true);
        java.util.Hashtable<Integer, javax.swing.JComponent> ticks = new java.util.Hashtable<>();
        ticks.put(0, tickLabel("All"));
        for (int m = 0; m < 12; m += 2) ticks.put(m + 1, tickLabel(RiskModel.MONTHS[m]));
        monthSlider.setLabelTable(ticks);
        monthSlider.setPreferredSize(new Dimension(400, 44));
        monthSlider.addChangeListener(e -> {
            if (sliderGuard) return;
            selectMonth(monthSlider.getValue());
        });
        months.add(monthSlider);
        monthValueLabel.setFont(Ui.font(Ui.TITLE, Font.BOLD));
        months.add(monthValueLabel);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        controls.add(new JLabel("Colour by:"));
        controls.add(metricBox);
        controls.add(new JLabel("   Show airports with:"));
        controls.add(minBox);

        JPanel windowRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        windowRow.add(windowLabel);
        yearSlider.setPreferredSize(new Dimension(320, 24));
        yearSlider.setFocusable(false);
        windowRow.add(yearSlider);
        windowLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 6));
        windowLabel.setToolTipText("Pools the most recent years into one season. "
                + "One year is mostly reporting noise; more years show the stable shape.");

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(months);
        top.add(controls);
        top.add(windowRow);
        add(top, BorderLayout.NORTH);

        view.setPreferredSize(new Dimension(900, 470));
        add(view, BorderLayout.CENTER);

        profile.setPreferredSize(new Dimension(900, 92));
        JPanel south = new JPanel(new BorderLayout(0, 2));
        profileLabel.setFont(Ui.font(Ui.CAPTION, Font.PLAIN));
        profileLabel.setForeground(Ui.muted());
        south.add(profileLabel, BorderLayout.NORTH);
        south.add(profile, BorderLayout.CENTER);
        note.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        note.setFont(Ui.font(Ui.BODY, Font.PLAIN));
        south.add(note, BorderLayout.SOUTH);
        add(south, BorderLayout.SOUTH);

        metricBox.addActionListener(e -> {
            view.setMetric(metric());
            refreshProfile();
            refreshNote();
        });
        minBox.addActionListener(e -> applyFilter());
        yearSlider.addChangeListener(e -> {
            if (sliderGuard || ctx.data == null) return;
            applyWindow();
        });
        sliderGuard = true;
        yearSlider.setValue(1);
        sliderGuard = false;
        refresh();   // the empty state explains itself before any data is loaded
    }

    /**
     * The slider pools the most recent N complete-in-file years. One year shows
     * a single noisy season; every year shows the long-run seasonal shape.
     */
    private void applyWindow() {
        if (ctx.data == null || airports.isEmpty()) return;
        int years = lastYear - firstYear + 1;
        int span = Math.max(1, Math.min(years, yearSlider.getValue()));
        int to = years - 1;
        int from = years - span;
        for (Marker m : airports) m.window(from, to);
        String range = span == 1 ? String.valueOf(firstYear + to)
                : (firstYear + from) + "\u2013" + (firstYear + to);
        // plain text, not HTML: the bold-run mis-measurement collided the label
        // with its own value at some widths
        windowLabel.setText(span == 1 ? "Last year (" + range + ")"
                : "Last " + span + " years (" + range + ")");
        applyFilter();
    }

    /** Called after every dataset change (import, demo load). */
    void refresh() {
        if (ctx.data != builtFor) {
            builtFor = ctx.data;
            airports.clear();
            sliderGuard = true;
            if (ctx.data != null) {
                airports.addAll(buildMarkers(ctx.data));
                int[] s = span(ctx.data);
                firstYear = s[0];
                lastYear = s[1];
                lastMonth = s[2];
                int years = Math.max(1, lastYear - firstYear + 1);
                yearSlider.setMinimum(1);
                yearSlider.setMaximum(years);
                yearSlider.setValue(years);          // start with everything pooled
                yearSlider.setEnabled(years > 1);
                monthSlider.setEnabled(true);
                playButton.setEnabled(true);
            } else {
                firstYear = lastYear = 0;
                lastMonth = 0;
                yearSlider.setMaximum(1);
                yearSlider.setValue(1);
                yearSlider.setEnabled(false);
                monthSlider.setEnabled(false);
                playTimer.stop();
                playButton.setText("Play");
                playButton.setEnabled(false);
                windowLabel.setText(" ");
            }
            sliderGuard = false;
            yearSlider.repaint();
        }
        if (ctx.data != null) applyWindow();
        else applyFilter();
        view.syncSelection(ctx.selectedAirport);
    }

    /** Called when another screen changes the shared airport selection. */
    void syncAirport() {
        view.syncSelection(ctx.selectedAirport);
    }

    private Metric metric() {
        return switch (metricBox.getSelectedIndex()) {
            case 1 -> Metric.ALL;
            case 2 -> Metric.SHARE;
            default -> Metric.DAMAGING;
        };
    }

    private int minStrikes() {
        return switch (minBox.getSelectedIndex()) {
            case 1 -> 10;
            case 2 -> 50;
            case 3 -> 250;
            default -> 1;
        };
    }

    /** Slider callback and self-test hook: 0 = All year, 1..12 = January..December. */
    void selectMonth(int index) {
        setMonth(index - 1);
    }

    private void setMonth(int m) {
        month = m;
        sliderGuard = true;
        monthSlider.setValue(m + 1);
        sliderGuard = false;
        monthValueLabel.setText(m < 0 ? "All year" : RiskModel.MONTHS[m]);
        view.setMonth(m);
        profile.setMark(m);              // the bar chart guards an out-of-range month
        refreshNote();
    }

    /** One animation step: December wraps to January; All year resumes at January. */
    private void stepMonth() {
        setMonth(month < 0 || month >= 11 ? 0 : month + 1);
    }

    private void togglePlay() {
        if (playTimer.isRunning()) {
            playTimer.stop();
            playButton.setText("Play");
            return;
        }
        if (ctx.data != null && month < 0) setMonth(0);   // start the sweep at January
        playTimer.start();
        playButton.setText("Pause");
    }

    private static JLabel tickLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Ui.font(Ui.CAPTION, Font.PLAIN));
        return l;
    }

    private void applyFilter() {
        int min = minStrikes();
        List<Marker> shown = new ArrayList<>();
        for (Marker m : airports) if (m.total >= min) shown.add(m);
        view.setMarkers(shown);
        refreshProfile();
        refreshNote();
    }

    /**
     * The airports currently drawn, summed by month. This is the curve a pooled
     * year window is supposed to make legible, so it uses the same metric and
     * the same airports as the map.
     */
    private void refreshProfile() {
        List<Marker> shown = view.shown();
        if (ctx.data == null || shown.isEmpty()) {
            profile.setValues(new double[0], new String[0], new String[0]);
            profileLabel.setText(" ");
            return;
        }
        int span = Math.max(1, yearSlider.getValue());
        int months = span == 1 ? Math.max(1, lastMonth) : 12;
        double[] v = new double[months];
        String[] labels = new String[months];
        String[] tips = new String[months];
        Metric m = metric();
        int years = span;
        for (int i = 0; i < months; i++) {
            double sum = 0;
            if (m == Metric.SHARE) {
                // a share is a ratio, so pool numerator and denominator instead of
                // averaging percentages: otherwise a 2-strike airport weighs as much
                // as a 12,000-strike hub.
                double all = 0, hurt = 0;
                for (Marker a : shown) {
                    all += a.strikes[i];
                    hurt += a.damaged[i];
                }
                sum = all == 0 ? 0 : 100.0 * hurt / all;
            } else {
                for (Marker a : shown) sum += a.value(m, i);
            }
            v[i] = sum;
            labels[i] = RiskModel.MONTHS[i];
            tips[i] = String.format(java.util.Locale.US, "%s %s: %,.0f over %d year%s",
                    RiskModel.MONTHS[i], m.label.toLowerCase(java.util.Locale.US),
                    sum, years, years == 1 ? "" : "s");
        }
        profile.setValues(v, labels, tips);
        int peak = 0;
        for (int i = 1; i < months; i++) if (v[i] > v[peak]) peak = i;
        String tail = m == Metric.SHARE
                ? String.format(java.util.Locale.US, "%.0f%%", v[peak])
                : String.format(java.util.Locale.US, "%,.0f · %.0f%% of the year", v[peak],
                        v[peak] * 100.0 / Math.max(1e-9, sum(v)));
        profileLabel.setText(String.format(
                "%s by month, airports plotted above \u2014 peak in %s (%s)",
                m.label, RiskModel.MONTHS[peak], tail));
    }

    /** The years the slider currently pools, e.g. "1990\u20132026" or "2026". */
    private String yearLabel() {
        int years = Math.max(1, lastYear - firstYear + 1);
        int span = Math.max(1, Math.min(years, yearSlider.getValue()));
        int from = firstYear + years - span;
        return span == 1 ? String.valueOf(from) : from + "\u2013" + lastYear;
    }

    private static double sum(double[] a) {
        double s = 0;
        for (double x : a) s += x;
        return s;
    }

    /**
     * One marker per airport, placed at the mean of its reports' positions.
     * Reports without coordinates are skipped, so an airport whose export has
     * none simply does not appear; the note under the map counts those.
     */
    static List<Marker> buildMarkers(StrikeData data) {
        int[] span = span(data);
        return buildMarkers(data, span[0], span[1]);
    }

    /**
     * {first year, last year, last month present in the last year}. The third
     * value matters: the FAA file is always running, so its last year is usually
     * incomplete and would understate the late months of a seasonal profile.
     */
    static int[] span(StrikeData data) {
        int first = Integer.MAX_VALUE, last = Integer.MIN_VALUE;
        for (FaaCsvParser.StrikeRecord r : data.allRecords()) {
            int y = r.date().getYear();
            if (y < first) first = y;
            if (y > last) last = y;
        }
        if (first == Integer.MAX_VALUE) return new int[] { 0, 0, 0 };
        int lastMonth = 0;
        for (FaaCsvParser.StrikeRecord r : data.allRecords()) {
            if (r.date().getYear() == last) lastMonth = Math.max(lastMonth, r.date().getMonthValue());
        }
        return new int[] { first, last, lastMonth };
    }

    static List<Marker> buildMarkers(StrikeData data, int firstYear, int lastYear) {
        int years = Math.max(1, lastYear - firstYear + 1);
        Map<String, Marker> byId = new LinkedHashMap<>();
        Map<String, double[]> position = new HashMap<>();   // id -> lat sum, lon sum, count
        for (FaaCsvParser.StrikeRecord r : data.allRecords()) {
            if (!r.located()) continue;
            String id = r.airportId();
            Marker m = byId.get(id);
            if (m == null) {
                m = new Marker(id);
                m.cumStrikes = new int[years][12];
                m.cumDamaged = new int[years][12];
                byId.put(id, m);
            }
            double[] p = position.get(id);
            if (p == null) {
                p = new double[3];
                position.put(id, p);
            }
            p[0] += r.lat();
            p[1] += r.lon();
            p[2] += 1;
            int yi = r.date().getYear() - firstYear;
            int month = r.date().getMonthValue() - 1;
            m.cumStrikes[yi][month]++;
            if (r.damaged()) m.cumDamaged[yi][month]++;
        }
        for (Marker m : byId.values()) {
            for (int y = 1; y < years; y++) {
                for (int mo = 0; mo < 12; mo++) {
                    m.cumStrikes[y][mo] += m.cumStrikes[y - 1][mo];
                    m.cumDamaged[y][mo] += m.cumDamaged[y - 1][mo];
                }
            }
            m.window(0, years - 1);
            double[] p = position.get(m.id);
            m.lat = p[0] / p[2];
            m.lon = p[1] / p[2];
        }
        return new ArrayList<>(byId.values());
    }

    private void refreshNote() {
        if (ctx.data == null) {
            note.setText("No dataset loaded. Import FAA data or load the demo in Data & Import.");
            note.setToolTipText(null);
            return;
        }
        int total = ctx.data.airportIds().size();
        int placed = airports.size();
        int shown = view.markerCount();
        int outside = view.outside();
        // one status line: the fact that matters, plus the exceptions that are
        // true right now. The standing explanations live in the tooltip (rule
        // 19 in UI-UX-PLAN.md), so the reader is not re-served a methodology
        // paragraph on every visit.
        StringBuilder s = new StringBuilder("<html>");
        s.append(String.format("<b>%,d of %,d airports plotted</b>", shown, total));
        if (placed < total) {
            s.append(String.format(" · %,d have no coordinates in the file", total - placed));
        }
        if (outside > 0) {
            s.append(String.format(" · %,d outside the drawn area (Alaska, Hawaii, "
                    + "territories, non-US)", outside));
        }
        if (shown < placed) {
            s.append(String.format(minStrikes() > 1
                    ? " · %,d below the strike filter"
                    : " · %,d with no reported strike in these years",
                    placed - shown));
        }
        s.append("</html>");
        note.setText(s.toString());
        int span = Math.max(1, Math.min(lastYear - firstYear + 1, yearSlider.getValue()));
        note.setToolTipText("<html><body style='width:520px'>"
                + "Colour and size show <b>" + metric().label + "</b> for "
                + (month < 0 ? "the whole year" : RiskModel.MONTHS[month]) + ". Grey dots "
                + "recorded none that month. Every month is graded on the same scale, so July "
                + "and January compare directly."
                + (yearSlider.isEnabled()
                    ? String.format("<br>Strikes are pooled over the %d year%s shown by the "
                        + "slider at the top — one year is mostly reporting noise.",
                        span, span == 1 ? "" : "s")
                    : "")
                + (yearSlider.getValue() == 1 && lastMonth < 12
                    ? String.format("<br>The file ends in %s %d: later months are missing "
                        + "data, not calm months.", RiskModel.MONTHS[lastMonth - 1], lastYear)
                    : "")
                + "</body></html>");
    }

    // -------------------------------------------------------------- geometry

    /**
     * Albers equal-area conic (spherical form): standard parallels 29.5 and
     * 45.5 N, central meridian 96 W, origin 37.5 N.
     */
    private static final class Geo {
        private static final double PHI1 = Math.toRadians(29.5);
        private static final double PHI2 = Math.toRadians(45.5);
        private static final double PHI0 = Math.toRadians(37.5);
        private static final double LAM0 = Math.toRadians(-96.0);
        private static final double N = (Math.sin(PHI1) + Math.sin(PHI2)) / 2;
        private static final double C = Math.cos(PHI1) * Math.cos(PHI1) + 2 * N * Math.sin(PHI1);
        private static final double RHO0 = Math.sqrt(C - 2 * N * Math.sin(PHI0)) / N;

        static final double MIN_X, MAX_X, MIN_Y, MAX_Y, W, H;
        static final Shape STATES;

        static {
            Path2D.Double path = new Path2D.Double();
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
            double minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
            double u = UsMapData.UNITS_PER_DEGREE;
            for (UsMapData.State st : UsMapData.STATES) {
                for (short[] ring : st.rings) {
                    if (ring.length < 6) continue;
                    boolean first = true;
                    for (int i = 0; i + 1 < ring.length; i += 2) {
                        double x = x(ring[i] / u, ring[i + 1] / u);
                        double y = y(ring[i] / u, ring[i + 1] / u);
                        if (first) {
                            path.moveTo(x, y);
                            first = false;
                        } else {
                            path.lineTo(x, y);
                        }
                        minX = Math.min(minX, x);
                        maxX = Math.max(maxX, x);
                        minY = Math.min(minY, y);
                        maxY = Math.max(maxY, y);
                    }
                    path.closePath();
                }
            }
            MIN_X = minX;
            MAX_X = maxX;
            MIN_Y = minY;
            MAX_Y = maxY;
            W = maxX - minX;
            H = maxY - minY;
            STATES = path;
        }

        static double x(double lon, double lat) {
            double rho = Math.sqrt(C - 2 * N * Math.sin(Math.toRadians(lat))) / N;
            return rho * Math.sin(N * (Math.toRadians(lon) - LAM0));
        }

        static double y(double lon, double lat) {
            double rho = Math.sqrt(C - 2 * N * Math.sin(Math.toRadians(lat))) / N;
            return RHO0 - rho * Math.cos(N * (Math.toRadians(lon) - LAM0));
        }
    }

    // ------------------------------------------------------------------ view

    private final class MapView extends JPanel {

        /** Colour ramp positions for classes 1..5; class 0 (nothing recorded) is grey. */
        private final double[] ramp = { 0.12, 0.32, 0.52, 0.72, 0.90 };

        private List<Marker> markers = List.of();
        private Metric metric = Metric.DAMAGING;
        private int month = -1;
        private int hover = -1;
        private int outside;
        private String selected;
        /**
         * Upper bounds of classes 1..4; class 5 is everything above the last one.
         * Fixed thresholds, not quantiles: quantiles would paint half the airports
         * in the top two colours whatever the data said, and the reader could not
         * tell 12 damaging strikes from 120.
         */
        private double[] cuts = { 2, 9, 29, 99 };

        // screen mapping, recomputed on every paint
        private double scale, ox, oy;
        // caches: 2,800 dots x 2 projections and one big path per paint is slow
        private Shape land;
        private int cacheW = -1, cacheH = -1;
        private double[] dotX = new double[0], dotY = new double[0];
        private boolean dotsDirty = true;
        private final Map<Integer, BufferedImage> sprites = new HashMap<>();
        private double maxRadius = 14;

        MapView() {
            setOpaque(false);
            setToolTipText(" ");   // registers the component with ToolTipManager
            addMouseMotionListener(new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) {
                    int i = indexAt(e.getX(), e.getY());
                    if (i != hover) {
                        hover = i;
                        setCursor(Cursor.getPredefinedCursor(
                                i >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                        repaint();
                    }
                }
            });
            addMouseListener(new MouseAdapter() {
                @Override public void mouseExited(MouseEvent e) {
                    if (hover >= 0) {
                        hover = -1;
                        repaint();
                    }
                }

                @Override public void mouseClicked(MouseEvent e) {
                    int i = indexAt(e.getX(), e.getY());
                    if (i < 0) return;
                    Marker m = markers.get(i);
                    ctx.selectAirport(m.id);          // shared with every other screen
                    selected = m.id;
                    repaint();
                    if (e.getClickCount() >= 2 && openProfile != null) openProfile.accept(m.id);
                }
            });
        }

        void setMarkers(List<Marker> m) {
            markers = List.copyOf(m);
            outside = countOutside();
            hover = -1;
            dotsDirty = true;
            maxRadius = markers.size() > 800 ? 7.5 : markers.size() > 200 ? 9.5 : 14;
            sprites.clear();          // radii changed, so the cached dots are stale
            repaint();
        }

        void setMetric(Metric m) {
            metric = m;
            cuts = switch (m) {
                case SHARE -> new double[] { 2, 5, 10, 20 };
                case ALL -> new double[] { 9, 49, 199, 999 };
                default -> new double[] { 2, 9, 29, 99 };
            };
            repaint();
        }

        void setMonth(int m) {
            month = m;
            repaint();
        }

        void syncSelection(String id) {
            selected = id;
            repaint();
        }

        int markerCount() { return markers.size(); }

        List<Marker> shown() { return markers; }

        int outside() { return outside; }

        private int bin(double v) {
            if (v <= 0) return 0;
            for (int i = 0; i < cuts.length; i++) if (v <= cuts[i]) return i + 1;
            return cuts.length + 1;
        }

        /**
         * Dot size adapts to how many airports are on the map. The full FAA file
         * puts 2,800 dots on one small map; at 14 px each they carpet it, so the
         * radius shrinks as the number of sites grows.
         */
        private double radius(int b) {
            double min = maxRadius > 10 ? 3.4 : 2.2;
            if (b == 0) return maxRadius > 10 ? 2.2 : 1.6;
            return min + (maxRadius - min) * (b - 1) / 4.0;
        }

        private Color dotColor(int b) {
            if (b == 0) return alpha(Charts.blend(fg(), bg(), 0.68), 150);
            return alpha(Charts.riskColor(ramp[b - 1]), 235);
        }

        /**
         * One pre-rendered dot per class. Antialiasing 2,800 ovals per repaint
         * costs about 90 ms; blitting two dozen sprites costs a few.
         */
        private BufferedImage sprite(int b) {
            BufferedImage img = sprites.get(b);
            if (img != null) return img;
            int r = (int) Math.ceil(radius(b)) + 1;
            img = new BufferedImage(2 * r, 2 * r, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(dotColor(b));
            g.fillOval(0, 0, 2 * r - 1, 2 * r - 1);
            if (b >= 3) {
                g.setColor(alpha(Charts.blend(dotColor(b), Color.BLACK, 0.45), 200));
                g.setStroke(new BasicStroke(1f));
                g.drawOval(0, 0, 2 * r - 2, 2 * r - 2);
            }
            g.dispose();
            sprites.put(b, img);
            return img;
        }

        private String legendLabel(int b) {
            if (b == 0) return "none";
            boolean pct = metric == Metric.SHARE;
            if (b == cuts.length + 1) {
                return pct ? "> " + pct(cuts[b - 2]) : "\u2265 " + count(cuts[b - 2] + 1);
            }
            double lo = b == 1 ? 0 : cuts[b - 2];
            double hi = cuts[b - 1];
            if (pct) return b == 1 ? "\u2264 " + pct(hi) : pct(lo) + "\u2013" + pct(hi);
            return count(Math.floor(lo) + 1) + "\u2013" + count(hi);
        }

        private String count(double v) {
            return String.format("%,d", Math.round(v));
        }

        private String pct(double v) {
            return v == Math.rint(v) ? String.format("%.0f%%", v) : String.format("%.1f%%", v);
        }

        private int countOutside() {
            int n = 0;
            for (Marker m : markers) {
                double x = Geo.x(m.lon, m.lat), y = Geo.y(m.lon, m.lat);
                if (x < Geo.MIN_X || x > Geo.MAX_X || y < Geo.MIN_Y || y > Geo.MAX_Y) n++;
            }
            return n;
        }

        // ---- painting

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            int w = getWidth(), h = getHeight();
            layoutMap(w, h);

            if (land == null || cacheW != w || cacheH != h) {
                land = transform().createTransformedShape(Geo.STATES);
                cacheW = w;
                cacheH = h;
                dotsDirty = true;
            }
            g.setColor(Charts.blend(bg(), fg(), 0.07));
            g.fill(land);

            drawMarkers(g);

            // borders on top: with 2,800 dots the coastline is what keeps the map readable
            g.setColor(Charts.blend(bg(), fg(), 0.34));
            g.setStroke(new BasicStroke(0.9f));
            g.draw(land);

            g.setFont(Ui.font(Ui.TITLE, Font.BOLD));
            g.setColor(fg());
            g.drawString(metric.title + " \u00b7 "
                    + (month < 0 ? "all months" : MONTH_LABELS[month + 1]), 16, 20);

            drawLegend(g, h);
        }

        private void layoutMap(int w, int h) {
            int pad = 14, titleH = 30, legendH = 42;
            double plotW = Math.max(20, w - 2.0 * pad);
            double plotH = Math.max(20, h - titleH - legendH);
            scale = Math.min(plotW / Geo.W, plotH / Geo.H);
            ox = pad + (plotW - Geo.W * scale) / 2;          // screen x of MIN_X
            oy = titleH + (plotH + Geo.H * scale) / 2;       // screen y of MIN_Y
        }

        private AffineTransform transform() {
            return new AffineTransform(scale, 0, 0, -scale,
                    ox - scale * Geo.MIN_X, oy + scale * Geo.MIN_Y);
        }

        /** Projects every dot once per layout; the month toggle only changes colours. */
        private void projectDots() {
            if (!dotsDirty && dotX.length == markers.size()) return;
            dotX = new double[markers.size()];
            dotY = new double[markers.size()];
            for (int i = 0; i < dotX.length; i++) {
                Marker m = markers.get(i);
                dotX[i] = px(m.lon, m.lat);
                dotY[i] = py(m.lon, m.lat);
            }
            dotsDirty = false;
        }

        private double px(double lon, double lat) {
            return ox + scale * (Geo.x(lon, lat) - Geo.MIN_X);
        }

        private double py(double lon, double lat) {
            return oy - scale * (Geo.y(lon, lat) - Geo.MIN_Y);
        }

        private int indexAt(int mx, int my) {
            if (scale <= 0 || markers.isEmpty()) return -1;
            int best = -1;
            double bestD = 14 * 14;
            projectDots();
            for (int i = 0; i < markers.size(); i++) {
                double dx = dotX[i] - mx;
                double dy = dotY[i] - my;
                double d = dx * dx + dy * dy;
                if (d < bestD) {
                    bestD = d;
                    best = i;
                }
            }
            return best;
        }

        private void drawMarkers(Graphics2D g) {
            if (markers.isEmpty()) {
                String msg = ctx.data == null
                        ? "No dataset loaded"
                        : "No airport in this dataset carries coordinates";
                g.setFont(Ui.font(Ui.BODY, Font.PLAIN));
                g.setColor(sub());
                FontMetrics fm = g.getFontMetrics();
                g.drawString(msg, (getWidth() - fm.stringWidth(msg)) / 2, getHeight() / 2);
                return;
            }
            // quiet airports first, so the busiest ones stay visible on top
            projectDots();
            Integer[] order = new Integer[markers.size()];
            for (int i = 0; i < order.length; i++) order[i] = i;
            Arrays.sort(order, (a, b) -> Double.compare(
                    markers.get(a).value(metric, month), markers.get(b).value(metric, month)));

            for (int index : order) {
                Marker m = markers.get(index);
                int b = bin(m.value(metric, month));
                double x = dotX[index], y = dotY[index];
                double r = radius(b);
                BufferedImage dot = sprite(b);
                g.drawImage(dot, (int) Math.round(x) - dot.getWidth() / 2,
                        (int) Math.round(y) - dot.getHeight() / 2, null);
                if (m.id.equals(selected)) {
                    g.setColor(new Color(120, 190, 255));
                    g.setStroke(new BasicStroke(2.2f));
                    int rd = (int) Math.round(2 * (r + 4));
                    g.drawOval((int) Math.round(x - r - 4), (int) Math.round(y - r - 4), rd, rd);
                }
                if (index == hover) {
                    g.setColor(Color.WHITE);
                    g.setStroke(new BasicStroke(1.8f));
                    int rd = (int) Math.round(2 * (r + 3));
                    g.drawOval((int) Math.round(x - r - 3), (int) Math.round(y - r - 3), rd, rd);
                }
            }
        }

        private void drawLegend(Graphics2D g, int h) {
            int y = h - 18;
            int x = 16;
            g.setFont(Ui.font(Ui.CAPTION, Font.PLAIN));
            FontMetrics fm = g.getFontMetrics();
            for (int b = 0; b <= cuts.length + 1; b++) {
                int r = (int) Math.round(radius(b));
                g.setColor(dotColor(b));
                g.fillOval(x, y - r, 2 * r, 2 * r);
                String label = legendLabel(b);
                g.setColor(sub());
                g.drawString(label, x + 2 * r + 6, y + 4);
                x += 2 * r + 6 + fm.stringWidth(label) + 20;
            }
        }

        @Override public String getToolTipText(MouseEvent e) {
            int i = indexAt(e.getX(), e.getY());
            if (i < 0) return null;
            Marker m = markers.get(i);
            int all = month < 0 ? m.total : m.strikes[month];
            int hurt = month < 0 ? m.damagedTotal : m.damaged[month];
            String when = month < 0 ? "All months" : RiskModel.MONTHS[month];
            return "<html><b>" + m.id + "</b><br>" + when + ": "
                    + String.format("%,d", all) + " strikes, "
                    + String.format("%,d", hurt) + " with damage ("
                    + (all == 0 ? "0%" : String.format("%.1f%%", 100.0 * hurt / all)) + ")<br>"
                    + "Whole dataset: " + String.format("%,d", m.total) + " strikes, "
                    + String.format("%,d", m.damagedTotal) + " with damage ("
                    + String.format("%.1f%%", 100.0 * m.damagedTotal / Math.max(1, m.total)) + ")"
                    + "</html>";
        }
    }

    // --------------------------------------------------------------- colours

    private static Color fg() {
        Color c = UIManager.getColor("Panel.foreground");
        return c != null ? c : Color.WHITE;
    }

    private static Color bg() {
        Color c = UIManager.getColor("Panel.background");
        return c != null ? c : new Color(60, 63, 65);
    }

    private static Color sub() {
        return Charts.blend(fg(), bg(), 0.45);
    }

    private static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }
}