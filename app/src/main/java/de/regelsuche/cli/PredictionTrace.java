package de.regelsuche.cli;

import java.util.ArrayDeque;
import java.util.List;

/** Arrival-ordered bounded measurements shared by the input reader and the chart. */
final class PredictionTrace {
    record Point(long number, double observed, double predicted) {
        double residual() { return observed - predicted; }
    }

    private final ArrayDeque<Point> points = new ArrayDeque<>();
    private final int capacity;
    private long count;

    PredictionTrace(int capacity) {
        if (capacity < 1 || capacity > 100_000) throw new IllegalArgumentException("--window muss zwischen 1 und 100000 liegen.");
        this.capacity = capacity;
    }

    synchronized void add(double observed, double predicted) {
        if (points.size() == capacity) points.removeFirst();
        points.addLast(new Point(++count, observed, predicted));
    }

    synchronized List<Point> snapshot() { return List.copyOf(points); }
    synchronized long count() { return count; }
}
