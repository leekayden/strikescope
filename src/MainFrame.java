import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Arrays;
import java.util.prefs.Preferences;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Box;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JLabel;
import javax.swing.KeyStroke;

/**
 * Main window: sidebar navigation + card panels + a demo-data banner.
 * Screens switch with Ctrl+1..8 (tooltip on each item shows the shortcut);
 * window bounds and the last selected airport persist across runs.
 */
final class MainFrame extends JFrame {

    private static final String[] NAV = {
            "Dashboard", "Risk Explorer", "Airports", "Risk Map", "Airport Profile",
            "Validation", "Data & Import", "About"
    };

    // persisted preferences (java.util.prefs): window bounds, maximized flag,
    // and the airport the previous session had selected
    private static final String PREF_BOUNDS = "window.bounds";       // "x,y,w,h"
    private static final String PREF_MAXIMIZED = "window.maximized";
    private static final String PREF_AIRPORT = "last.airport";

    private final AppContext ctx = new AppContext();
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JList<String> nav = new JList<>(NAV);
    private final JLabel banner = new JLabel(" ");
    private javax.swing.JLabel statusBar;
    private javax.swing.JProgressBar progressBar;

    private final DashboardPanel dashboard = new DashboardPanel(ctx);
    private final AnalysisPanels.Explorer explorer = new AnalysisPanels.Explorer(ctx);
    private final AirportsPanel airportsPanel = new AirportsPanel(ctx, this::setBusy);
    private final MapPanel mapPanel = new MapPanel(ctx, this::openProfile);
    private final AnalysisPanels.AirportProfile profile = new AnalysisPanels.AirportProfile(ctx);
    private final AnalysisPanels.Validation validation = new AnalysisPanels.Validation(ctx, this::setBusy);
    private final DataPanel dataPanel = new DataPanel(ctx, this::refreshAll, this::setBusy, this::openProfile);

    // every dataset page is wrapped so a missing dataset shows the red
    // no-data cross instead of an empty, half-built screen
    private final DataGate dashboardGate;
    private final DataGate explorerGate;
    private final DataGate airportsGate;
    private final DataGate mapGate;
    private final DataGate profileGate;
    private final DataGate validationGate;

    MainFrame() {
        setTitle("StrikeScope");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        Rectangle saved = savedBounds();
        if (saved != null) {
            setBounds(saved);
            if (prefs().getBoolean(PREF_MAXIMIZED, false)) setExtendedState(MAXIMIZED_BOTH);
        } else {
            setSize(1240, 820);
            setLocationRelativeTo(null);
        }
        setMinimumSize(new Dimension(1024, 700));
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { saveWindowState(); }
        });

        nav.setSelectedIndex(0);
        nav.setFixedCellHeight(44);
        nav.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        nav.setCellRenderer(new DefaultListCellRenderer() {
            @Override public java.awt.Component getListCellRendererComponent(JList<?> list,
                    Object value, int index, boolean selected, boolean focus) {
                java.awt.Component c = super.getListCellRendererComponent(list, value,
                        index, selected, focus);
                setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 6));
                setFont(Ui.font(Ui.BODY, selected ? Font.BOLD : Font.PLAIN));
                if (index >= 0 && index < NAV.length) {
                    setToolTipText(NAV[index] + " (Ctrl+" + (index + 1) + ")");
                }
                return c;
            }
        });
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setPreferredSize(new Dimension(190, 0));
        sidebar.add(nav, BorderLayout.NORTH);
        sidebar.add(Box.createVerticalGlue(), BorderLayout.CENTER);
        JLabel brand = new JLabel("<html><div style='padding:10px'><b>STRIKESCOPE</b> v"
                + AppVersion.VERSION + "</div></html>");
        brand.setForeground(Ui.muted());
        sidebar.add(brand, BorderLayout.SOUTH);
        nav.addListSelectionListener(e -> {
            String v = nav.getSelectedValue();
            if (v != null) {
                cards.show(content, v);
                updateStatusText();
            }
        });

        // Ctrl+1..8 jump straight to a screen (the tooltip on each nav item
        // advertises its own)
        javax.swing.InputMap im = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        javax.swing.ActionMap am = getRootPane().getActionMap();
        for (int i = 0; i < NAV.length; i++) {
            final int idx = i;
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_1 + i, KeyEvent.CTRL_DOWN_MASK),
                    "screen-" + i);
            am.put("screen-" + i, new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { selectScreen(idx); }
            });
        }

        dashboardGate = new DataGate(dashboard);
        explorerGate = new DataGate(explorer);
        airportsGate = new DataGate(airportsPanel);
        mapGate = new DataGate(mapPanel);
        profileGate = new DataGate(profile);
        validationGate = new DataGate(validation);
        content.add(dashboardGate, NAV[0]);
        content.add(explorerGate, NAV[1]);
        content.add(airportsGate, NAV[2]);
        content.add(mapGate, NAV[3]);
        content.add(profileGate, NAV[4]);
        content.add(validationGate, NAV[5]);
        content.add(dataPanel, NAV[6]);
        content.add(aboutPanel(), NAV[7]);

        banner.setOpaque(true);
        banner.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        banner.setBackground(Ui.AMBER);
        banner.setForeground(Ui.AMBER_TEXT);
        banner.setVisible(false);
        banner.setFont(Ui.font(Ui.MINOR, Font.BOLD));

        javax.swing.JLabel statusBar = new javax.swing.JLabel("  Dashboard");
        statusBar.setBorder(BorderFactory.createEmptyBorder(4, 14, 4, 14));
        statusBar.setForeground(Ui.muted());
        this.statusBar = statusBar;

        // updater progress surfaces here; the app updates itself silently otherwise
        UpdateManager.statusSink = msg ->
                javax.swing.SwingUtilities.invokeLater(() -> statusBar.setText("  " + msg));

        javax.swing.JProgressBar progressBar = new javax.swing.JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setVisible(false);
        progressBar.setPreferredSize(new Dimension(160, 14));
        this.progressBar = progressBar;

        JPanel north = new JPanel(new BorderLayout());
        north.add(banner, BorderLayout.NORTH);
        add(north, BorderLayout.NORTH);
        add(sidebar, BorderLayout.WEST);
        add(content, BorderLayout.CENTER);
        JPanel south = new JPanel(new BorderLayout());
        south.add(statusBar, BorderLayout.CENTER);
        south.add(progressBar, BorderLayout.EAST);
        add(south, BorderLayout.SOUTH);

        ctx.onAirportChange = () -> {
            dashboard.syncAirport();
            explorer.syncAirport();
            mapPanel.syncAirport();
            profile.syncAirport();
            validation.syncAirport();
            if (ctx.selectedAirport != null) {
                prefs().put(PREF_AIRPORT, ctx.selectedAirport);
            }
        };

        // start empty: the Data & Import screen explains both options
        nav.setSelectedIndex(6);
        cards.show(content, NAV[6]);
        updateGates();
    }

    // ------------------------------------------------------ screen switching

    /**
     * Selects a screen by index (the order of {@link #NAV}); the Ctrl+1..8
     * shortcuts and the screenshot harness (tools/Shot.java) both come through
     * here.
     */
    void selectScreen(int i) {
        nav.setSelectedIndex(i);
    }

    // -------------------------------------------- harness / self-test hooks

    /** Loads the demo dataset (the same path the Data &amp; Import button uses). */
    void loadDemoDataset() {
        selectScreen(6);
        dataPanel.loadDemo();
    }

    /** Loads an already-parsed dataset; used by tools/Shot.java for real FAA data. */
    void loadExternalDataset(StrikeData data) {
        selectScreen(6);
        dataPanel.loadDataset(data);
    }

    /** Map month for the screenshot harness: 0 = All year, 1..12 = January..December. */
    void selectMonthForShot(int index) {
        mapPanel.selectMonth(index);
    }

    // ---------------------------------------------------------- preferences

    private static Preferences prefs() {
        return Preferences.userNodeForPackage(StrikeScopeApp.class);
    }

    /** The saved window bounds, or null when there is none or it is off-screen. */
    private Rectangle savedBounds() {
        try {
            int[] b = Arrays.stream(prefs().get(PREF_BOUNDS, "").split(","))
                    .mapToInt(Integer::parseInt).toArray();
            if (b.length != 4 || b[2] < 700 || b[3] < 500) return null;
            Rectangle r = new Rectangle(b[0], b[1], b[2], b[3]);
            for (GraphicsDevice gd
                    : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
                if (gd.getDefaultConfiguration().getBounds().intersects(r)) return r;
            }
            return null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void saveWindowState() {
        Rectangle b = getBounds();
        prefs().put(PREF_BOUNDS, b.x + "," + b.y + "," + b.width + "," + b.height);
        prefs().putBoolean(PREF_MAXIMIZED, (getExtendedState() & MAXIMIZED_BOTH) != 0);
    }

    // ------------------------------------------------------------- refreshes

    private void refreshAll() {
        // restore the previous session's airport once a dataset is present;
        // drop it silently when this dataset does not carry that airport
        if (ctx.data != null && ctx.selectedAirport == null) {
            String last = prefs().get(PREF_AIRPORT, "");
            if (!last.isEmpty() && ctx.data.airportIds().contains(last)) {
                ctx.selectedAirport = last;
            }
        }
        dashboard.refresh();
        explorer.refresh();
        airportsPanel.refresh();
        mapPanel.refresh();
        profile.refresh();
        validation.refresh();
        dataPanel.refresh();
        updateGates();
        updateStatusText();
        boolean demo = ctx.data != null && ctx.data.isDemo();
        banner.setVisible(demo);
        banner.setText("  Demo data — synthetic figures for KDEN, VIDP and WSSS. "
                + "Import FAA data in Data & Import for real figures.  ");
    }

    /**
     * Blank every page whose numbers come from the dataset while there is
     * nothing to draw: no dataset at all, or a dataset too small to model
     * (no airport with 50 or more reports). Data & Import and About stay live.
     * The hint carries a pathway button (rule 21): the empty state leads
     * straight to the fix, not just a sentence about it.
     */
    private void updateGates() {
        boolean hasData = ctx.data != null;
        boolean hasModels = hasData && !ctx.models.isEmpty();
        String noData = "No dataset loaded. Import FAA data or load the demo in Data & Import.";
        String noModels = "No airport has 50+ reports — too few to build a risk model. "
                + "Import the full export or load the demo.";
        dashboardGate.setUnavailable(!hasModels, hasModels ? "" : (hasData ? noModels : noData),
                "Import data…", () -> selectScreen(6));
        explorerGate.setUnavailable(!hasModels, hasModels ? "" : (hasData ? noModels : noData),
                "Import data…", () -> selectScreen(6));
        profileGate.setUnavailable(!hasModels, hasModels ? "" : (hasData ? noModels : noData),
                "Import data…", () -> selectScreen(6));
        validationGate.setUnavailable(!hasModels, hasModels ? "" : (hasData ? noModels : noData),
                "Import data…", () -> selectScreen(6));
        airportsGate.setUnavailable(!hasData, hasData ? "" : noData,
                "Import data…", () -> selectScreen(6));
        mapGate.setUnavailable(!hasData, hasData ? "" : noData,
                "Import data…", () -> selectScreen(6));
    }

    private void updateStatusText() {
        String page = nav.getSelectedValue() == null ? "-" : nav.getSelectedValue();
        statusBar.setText("  " + page + (ctx.data == null
                ? "  |  no dataset loaded"
                : "  |  " + String.format("%,d", ctx.data.size()) + " records"
                        + (ctx.selectedAirport != null ? "  |  " + ctx.selectedAirport : "")));
        // the window title carries the source, like the display it imitates
        if (ctx.data == null) {
            setTitle("StrikeScope");
        } else {
            setTitle("StrikeScope — "
                    + (ctx.selectedAirport != null ? ctx.selectedAirport : "no airport selected")
                    + (ctx.data.isDemo() ? " (demo)" : ""));
        }
    }

    /** Double-click on a dot in the risk map: jump to that airport profile. */
    private void openProfile(String airport) {
        ctx.selectAirport(airport);
        // the profile screen lists modelable airports only (50+ records)
        if (ctx.models.containsKey(airport)) {
            selectScreen(4);   // Airport Profile
        } else {
            statusBar.setText("  " + airport + ": too few records for a profile (needs 50+)");
        }
    }

    /** Called by long-running tasks (import, backtest): shows the progress bar. */
    private void setBusy(Boolean busy, String message) {
        UpdateManager.appBusy = busy;
        progressBar.setVisible(busy);
        if (busy) statusBar.setText("  " + message);
        else updateStatusText();
    }

    private JScrollPane aboutPanel() {
        JEditorPane ep = new JEditorPane("text/html",
                "<html><body style='width:860px; padding:14px; line-height:1.45'>"
                + "<p style='color:" + Ui.mutedHex() + "'><b>Version " + AppVersion.VERSION
                + "</b> · student project AY2026/27. The app checks GitHub Releases in the "
                + "background and updates itself. Progress shows on the status bar.</p>"
                + "<h2>What this tool does</h2>"
                + "<p>StrikeScope turns an airport's own strike history into a <b>relative risk index "
                + "by month and hour of day</b>, so a wildlife-control team can cover the windows where "
                + "strikes cluster. It does not detect birds and it does not promise zero strikes. "
                + "It answers <i>when</i>, not <i>whether</i>.</p>"
                + "<p>The 7-day outlook, the month by hour explorer and the cross-airport Airports screen "
                + "all use that index. The Airports screen shows one row per airport, so peak months "
                + "compare across the whole database.</p>"
                + "<p>The <b>Risk Map</b> puts every airport on a map of the contiguous United States "
                + "and colours it by damaging activity for the month you pick. It reads the LATITUDE "
                + "and LONGITUDE columns of the FAA export. The state outlines come from Natural Earth "
                + "(naturalearthdata.com), which is public domain.</p>"
                + "<h2>Model</h2>"
                + "<p><code>risk(month, hour) = mean reported strikes per day in that month x "
                + "hour-of-day activity weight</code>, normalised to the airport's own peak (0 to 100). "
                + "Hour weights blend strikes with a recorded clock time and the Dawn/Day/Dusk/Night "
                + "bucket of the rest. Every number traces back to a count.</p>"
                + "<h2>Limitations</h2>"
                + "<ul>"
                + "<li><b>Reporting bias.</b> The database counts REPORTED strikes. Reporting improved "
                + "since 1990, and airports with active programmes report more. Cross-airport comparison "
                + "mostly measures reporting effort.</li>"
                + "<li><b>Relative, not absolute.</b> 80/100 does not mean '80% chance of a strike'.</li>"
                + "<li><b>Traffic exposure.</b> Busier years have more strikes. A serious version "
                + "normalises per aircraft movement (FAA/BTS data).</li>"
                + "<li><b>Weather not modelled yet.</b> The index is climatology. The next step is wind, "
                + "visibility and season from METAR archives.</li>"
                + "</ul>"
                + "<h2>Data</h2>"
                + "<p>FAA National Wildlife Strike Database, wildlife.faa.gov (US public domain). Species "
                + "names in the demo dataset are plausible per airport, but the demo numbers are "
                + "synthetic. Figures were checked against the FAA's annual report series.</p>"
                + "<h2>Next steps</h2>"
                + "<p>Weather-conditioned risk (METAR archive), damage severity by species mass, "
                + "per-runway risk from ADS-B tracks, and a patrol-schedule optimiser that turns the "
                + "risk grid into staff rosters.</p>"
                + "</body></html>");
        ep.setEditable(false);
        ep.setBorder(null);
        return new JScrollPane(ep);
    }
}
