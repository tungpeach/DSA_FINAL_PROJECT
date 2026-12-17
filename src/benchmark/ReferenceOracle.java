package benchmark;

import engine.TrendingEngine;
import model.Event;
import model.ItemCount;

import java.util.*;

public class ReferenceOracle implements TrendingEngine {
    private long windowSize;
    private long currentTime = Long.MIN_VALUE;
    private final ArrayDeque<Event> window = new ArrayDeque<>();
    private final Map<String, Integer> counts = new HashMap<>();

    public ReferenceOracle(long windowSize) {
        this.windowSize = windowSize;
    }

    @Override
    public void reset(long windowSize) {
        this.windowSize = windowSize;
        this.currentTime = Long.MIN_VALUE;
        this.window.clear();
        this.counts.clear();
    }

    @Override
    public void push(Event event) {
        if (event.timestamp > currentTime) {
            currentTime = event.timestamp;
        }
        window.addLast(event);
        counts.merge(event.itemId, 1, Integer::sum);
        evictExpired();
    }

    @Override
    public void advanceTime(long t) {
        if (t > currentTime) {
            currentTime = t;
            evictExpired();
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
            }
        }
    }

    @Override
    public List<ItemCount> topK(int k) {
        if (k <= 0 || counts.isEmpty()) {
            return Collections.emptyList();
        }
        List<ItemCount> list = new ArrayList<>(counts.size());
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            list.add(new ItemCount(entry.getKey(), entry.getValue()));
        }
        list.sort(Comparator.comparingInt((ItemCount ic) -> ic.count)
                .reversed()
                .thenComparing(ic -> ic.itemId));
        return new ArrayList<>(list.subList(0, Math.min(k, list.size())));
    }

    @Override
    public String getName() {
        return "ReferenceOracle";
    }
}