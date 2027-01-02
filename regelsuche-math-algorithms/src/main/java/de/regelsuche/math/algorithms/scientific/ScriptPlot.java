package de.regelsuche.math.algorithms.scientific;

import java.util.Locale;

/** Standalone, script-free SVG. Plot observations individually, never connect unrelated rows. */
final class ScriptPlot {
    private static final String BLUE = "#2154b8";
    private static final String GREY = "#84939f";
    private static final String RED = "#b33926";
    private final StringBuilder svg = new StringBuilder();

    private record Range(double low, double high) {
        double ratio(double v) {
            if (low == high) return .5;
            if (Double.isFinite(high - low)) return (v - low) / (high - low);
            return (.5 * v - .5 * low) / (.5 * high - .5 * low);
        }

        double tick(int i) {
            return low * ((4 - i) / 4.0) + high * (i / 4.0);
        }

        static Range of(double[] values, double[] reference) {
            double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
            for (double[] series : new double[][]{values, reference})
                for (double v : series) if (Double.isFinite(v)) {
                    lo = Math.min(lo, v);
                    hi = Math.max(hi, v);
                }
            return lo > hi ? new Range(0, 0) : new Range(lo, hi);
        }
    }

    private void add(String format, Object... args) { svg.append(String.format(Locale.ROOT, format, args)); }

    private void point(double x, double y, String color, int row, double value) {
        add("<circle cx='%.2f' cy='%.2f' r='4' fill='%s' opacity='.82'><title>%d · %.8g</title></circle>",
                x, y, color, row + 1, value);
    }

    private void axes(Range x, Range y) {
        for (int i = 0; i <= 4; i++) {
            if (i == 2 || x.high != x.low) {
                int dx = 110 + 182 * i;
                add("<path d='M%d 85v300' stroke='#e0e6ea'/><text x='%d' y='414' text-anchor='middle'>%.5g</text>",
                        dx, dx, x.tick(i));
            }
            if (i == 2 || y.high != y.low) {
                int dy = 385 - 75 * i;
                add("<path d='M110 %dh728' stroke='#e0e6ea'/><text x='99' y='%d' text-anchor='end'>%.5g</text>",
                        dy, dy + 5, y.tick(i));
            }
        }
    }

    String draw(String name, String horizontal, double[] x, double[] values, String label, double[] reference) {
        var cols = Range.of(x, new double[0]);
        var rows = Range.of(values, reference);
        add("<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 920 470' font-family='sans-serif' font-size='13' fill='#263749'>");
        add("<rect width='920' height='470' fill='white'/><text x='110' y='37' font-size='20' font-weight='600'>%s</text>", name);
        add("<text x='110' y='63' fill='%s'>● %s</text>", BLUE, name);
        if (reference.length > 0) add("<text x='410' y='63' fill='%s'>● %s</text>", GREY, label);
        axes(cols, rows);
        int gaps = 0;
        int stride = Math.max(1, (values.length + 3999) / 4000);
        for (int j = 0; j < values.length; j++) {
            boolean valid = Double.isFinite(values[j]);
            if (!valid) gaps++;
            if (j % stride != 0) continue;
            double px = 110 + 728 * cols.ratio(x[j]);
            if (reference.length > 0) point(px, 385 - 300 * rows.ratio(reference[j]), GREY, j, reference[j]);
            if (valid) point(px, 385 - 300 * rows.ratio(values[j]), BLUE, j, values[j]);
            else add("<path d='M%.2f 380v10' stroke='%s' stroke-width='3'/>", px, RED);
        }
        add("<text x='838' y='63' text-anchor='end' fill='%s'>Lücken %d / %d</text>", RED, gaps, values.length);
        add("<text x='474' y='447' text-anchor='middle'>%s</text>", horizontal);
        if (stride > 1) add("<text x='110' y='447'>Jede %d. Zeile</text>", stride);
        return svg.append("</svg>").toString();
    }
}
