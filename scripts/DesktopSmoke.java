import java.awt.Frame;
import java.awt.Robot;
import java.awt.event.InputEvent;
import java.awt.event.WindowEvent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

class DesktopSmoke {
    public static void main(String[] args) throws Exception {
        var robot = new Robot();
        var clicked = new java.util.concurrent.atomic.AtomicBoolean();
        var timer = new Timer(250, event -> {
            for (var frame : Frame.getFrames()) {
                if (!frame.isShowing()) continue;
                if (frame.getTitle().equals("Probe 1")) {
                    ((Timer) event.getSource()).stop();
                    System.out.println("PASS Desktop click");
                    frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
                } else if (frame.getTitle().equals("Cloud Lists")) {
                    var pos = frame.getLocationOnScreen();
                    var pixel = robot.getPixelColor(pos.x + frame.getInsets().left + 14, pos.y + frame.getInsets().top + 25);
                    if (pixel.getBlue() <= pixel.getGreen() || !clicked.compareAndSet(false,true)) continue;
                    robot.mouseMove(pos.x + frame.getInsets().left + 40, pos.y + frame.getInsets().top + 25);
                    robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
                    robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
                }
            }
        });
        SwingUtilities.invokeLater(timer::start);
        app.lists.MainKt.main();
    }
}
