package de.regelsuche.cli;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.ToDoubleFunction;
import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** Both display modes draw the same arrival-ordered window and keep the residual on its own scale. */
final class PredictionPlot extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int WIDTH = 1060, HEIGHT = 700;
    private static final Color INK = new Color(34, 48, 62), MUTED = new Color(81, 96, 110);
    private static final Color GRID = new Color(214, 223, 229), BACKGROUND = new Color(246, 248, 249);
    private static final Color MEASURED = new Color(8, 113, 94), MODEL = new Color(38, 82, 164), ERROR = new Color(154, 60, 66);
    private final String formula;
    private transient List<PredictionTrace.Point> points = List.of();
    private String status = "Warte auf Messdaten";

    private PredictionPlot(String formula) {
        this.formula = formula;
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        getAccessibleContext().setAccessibleName("Messwerte, Modellvorhersage und Residuum");
        setToolTipText(formula);
    }

    @FunctionalInterface interface InputTask { void read() throws IOException; }

    static int show(String formula, PredictionTrace trace, InputTask task, PrintStream out) throws IOException {
        var done = new CountDownLatch(1);
        var status = new AtomicReference<>("Live");
        var error = new AtomicReference<String>();
        Thread reader = Thread.ofVirtual().unstarted(() -> {
            try {
                task.read();
                status.set("Strom beendet");
            } catch (IOException | IllegalArgumentException ex) {
                if (!Thread.currentThread().isInterrupted()) {
                    error.set(ex.getMessage());
                    status.set("Eingabefehler");
                    out.println("Messdatenmonitor: " + ex.getMessage());
                }
            }
        });
        try {
            SwingUtilities.invokeAndWait(() -> {
                var frame = new JFrame("Messdatenmonitor · Regelsuche");
                var panel = new PredictionPlot(formula);
                frame.setContentPane(panel);
                frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                frame.pack();
                frame.setMinimumSize(new Dimension(560, 480));
                frame.setLocationByPlatform(true);
                var timer = new Timer(100, event -> {
                    if (trace.count() != panel.lastNumber() || !status.get().equals(panel.status)) {
                        panel.updateWindow(trace.snapshot(), status.get());
                        panel.repaint();
                    }
                });
                frame.addWindowListener(new WindowAdapter() {
                    @Override public void windowClosed(WindowEvent event) {
                        timer.stop();
                        reader.interrupt();
                        done.countDown();
                    }
                });
                reader.start();
                timer.start();
                frame.setVisible(true);
            });
            done.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("Fenster unterbrochen.", ex);
        } catch (InvocationTargetException ex) {
            throw new IOException("Fenster konnte nicht geöffnet werden.", ex.getCause());
        }
        return error.get() == null ? 0 : 1;
    }

    static void write(Path path, String formula, PredictionTrace trace) throws IOException {
        var panel = new PredictionPlot(formula);
        panel.updateWindow(trace.snapshot(), "Strom beendet");
        panel.setSize(WIDTH, HEIGHT);
        var image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try {
            panel.paint(g);
        } finally {
            g.dispose();
        }
        try (var output = java.nio.file.Files.newOutputStream(path)) {
            ImageIO.write(image, "png", output);
        }
    }

    private long lastNumber() { return points.isEmpty() ? 0 : points.getLast().number(); }

    private void updateWindow(List<PredictionTrace.Point> snapshot, String state) {
        points = snapshot;
        status = state;
        String description = state + ". " + formula;
        if (!points.isEmpty()) {
            var p = points.getLast();
            description += ". Messpunkt " + p.number() + ", Messwert " + p.observed() + ", Modell "
                    + p.predicted() + ", Residuum " + p.residual();
        }
        getAccessibleContext().setAccessibleDescription(description);
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        var g = (Graphics2D) graphics.create();
        try {
            int width = getWidth(), height = getHeight();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(BACKGROUND);
            g.fillRect(0, 0, width, height);
            g.setColor(INK);
            font(g, Font.BOLD, 25);
            g.drawString("Messung und Modell", 26, 41);
            font(g, Font.PLAIN, 13);
            g.setColor(MUTED);
            int statusWidth = g.getFontMetrics().stringWidth(status);
            g.drawString(status, width - 26 - statusWidth, 37);
            String label = "Formel   " + formula;
            g.drawString(fitLabel(label, g.getFontMetrics(), width - 52), 26, 64);

            var values = new Range();
            double errorLimit = 0;
            for (var p : points) {
                values.include(p.observed());
                values.include(p.predicted());
                if (Double.isFinite(p.residual())) errorLimit = Math.max(errorLimit, Math.abs(p.residual()));
            }
            var residual = new Range();
            residual.include(-errorLimit);
            residual.include(errorLimit);
            int row = (height - 120) / 3;
            band(g, 84, row, width, "Messwerte", MEASURED, values, PredictionTrace.Point::observed);
            band(g, 84 + row, row, width, "Modellvorhersage", MODEL, values, PredictionTrace.Point::predicted);
            band(g, 84 + 2 * row, row, width, "Residuum  ·  Messwert − Modell", ERROR, residual, PredictionTrace.Point::residual);
            font(g, Font.PLAIN, 12);
            g.setColor(MUTED);
            String axis = "Messpunkt in Eingangsreihenfolge";
            g.drawString(axis, (width - g.getFontMetrics().stringWidth(axis)) / 2, height - 13);
            if (!points.isEmpty()) {
                g.drawString(Long.toString(points.getFirst().number()), 100, height - 13);
                String last = Long.toString(lastNumber());
                g.drawString(last, width - 40 - g.getFontMetrics().stringWidth(last), height - 13);
            }
        } finally {
            g.dispose();
        }
    }

    private void band(Graphics2D g, int y, int height, int width, String title, Color color,
                      Range range, ToDoubleFunction<PredictionTrace.Point> value) {
        int left = 100, right = width - 40, top = y + 32, bottom = y + height - 14;
        g.setColor(Color.WHITE);
        g.fillRoundRect(18, y, width - 36, height - 5, 12, 12);
        g.setColor(color);
        font(g, Font.BOLD, 14);
        g.drawString(title, 31, y + 22);
        if (points.isEmpty()) return;
        font(g, Font.PLAIN, 11);
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i < 3; i++) {
            double fraction = i * .5;
            int level = (int) Math.round(bottom - fraction * (bottom - top));
            g.setColor(GRID);
            g.drawLine(left, level, right, level);
            if (range.min != range.max || i == 1) {
                g.setColor(MUTED);
                String tick = tick(range.min * (1 - fraction) + range.max * fraction);
                g.drawString(tick, left - 9 - g.getFontMetrics().stringWidth(tick), level + 4);
            }
        }
        g.setColor(color);
        g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        var path = new Path2D.Double();
        boolean connected = false;
        int size = points.size();
        for (int i = 0; i < size; i++) {
            double v = value.applyAsDouble(points.get(i));
            if (!Double.isFinite(v)) {
                connected = false;
                continue;
            }
            double x = size == 1 ? (left + right) * .5 : left + (double) i * (right - left) / (size - 1);
            double pixel = top + (1 - range.position(v)) * (bottom - top);
            if (connected) path.lineTo(x, pixel);
            else path.moveTo(x, pixel);
            if (!connected || size <= 120) g.fillOval((int) Math.round(x) - 2, (int) Math.round(pixel) - 2, 4, 4);
            connected = true;
        }
        g.draw(path);
    }

    static String fitLabel(String label, FontMetrics metrics, int width) {
        if (metrics.stringWidth(label) <= width) return label;
        String ellipsis = "…";
        int available = width - metrics.stringWidth(ellipsis);
        if (available < 0) return "";
        int left = 0, right = label.codePointCount(0, label.length());
        while (left < right) {
            int middle = (left + right + 1) >>> 1;
            int end = label.offsetByCodePoints(0, middle);
            if (metrics.stringWidth(label.substring(0, end)) <= available) left = middle;
            else right = middle - 1;
        }
        return label.substring(0, label.offsetByCodePoints(0, left)).stripTrailing() + ellipsis;
    }

    private static void font(Graphics2D g, int style, int size) {
        g.setFont(new Font(Font.SANS_SERIF, style, size));
    }

    private static String tick(double value) {
        double abs = Math.abs(value);
        if (abs != 0 && (abs < .001 || abs >= 100000)) return String.format(Locale.GERMANY, "%.2e", value);
        return NumberFormat.getNumberInstance(Locale.GERMANY).format(value);
    }

    private static final class Range {
        double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;

        void include(double v) {
            if (Double.isFinite(v)) {
                min = Math.min(min, v);
                max = Math.max(max, v);
            }
        }

        double position(double v) {
            if (min == max) return .5;
            double span = max - min;
            return Double.isFinite(span) ? (v - min) / span : (v * .5 - min * .5) / (max * .5 - min * .5);
        }
    }
}
