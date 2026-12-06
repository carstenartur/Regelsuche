package de.regelsuche.search.strategy;

import java.util.AbstractQueue;
import java.util.Comparator;
import java.util.Iterator;
import java.util.PriorityQueue;
import java.util.TreeMap;

/** A pending state occupies one queue only. Empty depth buckets are discarded. */
final class DepthScheduledFrontier extends AbstractQueue<SearchState> {
    private final TreeMap<Integer, PriorityQueue<SearchState>> byDepth = new TreeMap<>();
    private final Comparator<SearchState> order;
    private int size;
    private long removals;

    DepthScheduledFrontier(Comparator<SearchState> order) {
        this.order = order;
    }

    @Override public boolean offer(SearchState state) {
        byDepth.computeIfAbsent(state.depth(), ignored -> new PriorityQueue<>(order)).add(state);
        size++;
        return true;
    }

    @Override public SearchState peek() {
        if (size == 0) return null;
        if ((removals + 1) % 4 == 0) return byDepth.lastEntry().getValue().element();
        SearchState best = null;
        for (var bucket : byDepth.values()) {
            SearchState head = bucket.element();
            if (best == null || order.compare(head, best) < 0) best = head;
        }
        return best;
    }

    @Override public SearchState poll() {
        SearchState head = peek();
        if (head == null) return null;
        var bucket = byDepth.get(head.depth());
        bucket.remove();
        if (bucket.isEmpty()) byDepth.remove(head.depth());
        size--;
        removals++;
        return head;
    }

    @Override public int size() { return size; }
    @Override public Iterator<SearchState> iterator() {
        return byDepth.values().stream().flatMap(PriorityQueue::stream).iterator();
    }
}
