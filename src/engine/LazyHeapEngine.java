package engine;

import model.Event;
import model.ItemCount;

import java.util.*;

public class LazyHeapEngine implements TrendingEngine {
    private long windowSize;
    private long currentTime = Long.MIN_VALUE;
    private final ArrayDeque<Event> window = new ArrayDeque<>();
    private final Map<String, Integer> counts = new HashMap<>();

    private static final Comparator<ItemCount> ORDER = Comparator
            .comparingInt((ItemCount ic) -> ic.count)
            .reversed()
            .thenComparing(ic -> ic.itemId);

    private final PriorityQueue<ItemCount> maxHeap = new PriorityQueue<>(ORDER);

    public LazyHeapEngine(long windowSize) {
        this.windowSize = windowSize;
    }

    @Override
    public void reset(long windowSize) {
        this.windowSize = windowSize;
        this.currentTime = Long.MIN_VALUE;
        this.window.clear();
        this.counts.clear();
        this.maxHeap.clear();
    }

    @Override
    public void push(Event event) {
        if (event.timestamp > currentTime) {
            currentTime = event.timestamp;
        }
        window.addLast(event);

        int newCount = counts.merge(event.itemId, 1, Integer::sum);
        maxHeap.offer(new ItemCount(event.itemId, newCount));

        evictExpired();
        maybeCompactHeap();
    }

    @Override
    public void advanceTime(long t) {
        if (t > currentTime) {
            currentTime = t;
            evictExpired();
            maybeCompactHeap();
        }
    }

    private void evictExpired() {
        long cutoff = currentTime - windowSize;
        while (!window.isEmpty() && window.peekFirst().timestamp <= cutoff) {
            Event old = window.removeFirst();
            int remaining = counts.get(old.itemId) - 1;
            if (remaining <= 0) {
                counts.remove(old.itemId);
            } else {
                counts.put(old.itemId, remaining);
                maxHeap.offer(new ItemCount(old.itemId, remaining));
            }
        }
    }

    // Prevents unbounded memory growth from stale heap entries
    private void maybeCompactHeap() {
        if (maxHeap.size() > 4 * Math.max(100, counts.size())) {
            maxHeap.clear();
            for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                maxHeap.offer(new ItemCount(entry.getKey(), entry.getValue()));
            }
        }
    }

    @Override
    public List<ItemCount> topK(int k) {
        if (k <= 0 || counts.isEmpty()) {
            return Collections.emptyList();
        }
        List<ItemCount> result = new ArrayList<>(Math.min(k, counts.size()));
        Set<String> seen = new HashSet<>();

        while (result.size() < k && !maxHeap.isEmpty()) {
            ItemCount top = maxHeap.poll();
            Integer actualCount = counts.get(top.itemId);

            // Skip stale entries or duplicates already picked
            if (actualCount != null && actualCount == top.count && seen.add(top.itemId)) {
                result.add(top);
            }
        }

        // Push valid popped items back so future topK() calls still see them
        for (ItemCount ic : result) {
            maxHeap.offer(ic);
        }
        return result;
    }

    @Override
    public String getName() {
        return "LazyHeapEngine";
    }
}