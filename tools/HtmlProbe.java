import javax.imageio.ImageIO;
import javax.swing.UIManager;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.io.File;

/**
 * One-off diagnostic: does the HTML bold-run overlap exist ON SCREEN, or only
 * in the harness's offscreen BufferedImage captures?
 *
 * Shows the real MainFrame (About screen) on the primary screen, captures the
 * window region with java.awt.Robot (what the user actually sees), then also
 * paints the same view offscreen. Writes:
 *   .zwork/probe-robot.png     — on-screen truth
 *   .zwork/probe-offscreen.png — harness-style capture
 */
public final class HtmlProbe {

    public static void main(String[] args) throws Exception {
        Ui.pinSessionLocale();
        UIManager.put("defaultFont", new javax.swing.plaf.FontUIResource("Segoe UI", 0, 13));
        com.formdev.flatlaf.FlatDarkLaf.setup();
        UIManager.put("TitlePane.unifiedBackground", Boolean.TRUE);

        MainFrame frame = new MainFrame();
        frame.pack();
        frame.setSize(1240, 820);
        frame.setLocation(0, 0);
        frame.loadDemoDataset();
        frame.selectScreen(7);              // About
        frame.setVisible(true);
        Thread.sleep(1500);                 // let the EDT settle and paint fully

        GraphicsDevice gd = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getScreenDevices()[0];
        Rectangle bounds = new Rectangle(1240, 830);
        BufferedImage shot = new Robot(gd).createScreenCapture(bounds);
        ImageIO.write(shot, "png", Path.of(".zwork/probe-robot.png").toFile());

        var pane = frame.getContentPane();
        BufferedImage off = new BufferedImage(pane.getWidth(), pane.getHeight(),
                BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = off.createGraphics();
        pane.paint(g);
        g.dispose();
        ImageIO.write(off, "png", Path.of(".zwork/probe-offscreen.png").toFile());

        frame.dispose();
        System.out.println("probe done: .zwork/probe-robot.png, .zwork/probe-offscreen.png");
    }
}
