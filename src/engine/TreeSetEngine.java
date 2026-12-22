package engine;

import model.Event;
import model.ItemCount;

import java.util.*;

public class TreeSetEngine implements TrendingEngine {
    private long windowSize;
    private long currentTime = Long.MIN_VALUE;
    private final ArrayDeque<Event> window = new ArrayDeque<>();
    private final Map<String, Integer> counts = new HashMap<>();

    // Keep sorted: highest count first, then itemId alphabetically (A -> Z)
    private static final Comparator<ItemCount> ORDER = Comparator
            .comparingInt((ItemCount ic) -> ic.count)
            .reversed()
            .thenComparing(ic -> ic.itemId);

    private final TreeSet<ItemCount> sorted = new TreeSet<>(ORDER);

    public TreeSetEngine(long windowSize) {
        this.windowSize = windowSize;
    }

    @Override
    public void reset(long windowSize) {
        this.windowSize = windowSize;
        this.currentTime = Long.MIN_VALUE;
        this.window.clear();
        this.counts.clear();
        this.sorted.clear();
    }

    @Override
    public void push(Event event) {
        if (event.timestamp > currentTime) {
            currentTime = event.timestamp;
        }
        window.addLast(event);

        int oldCount = counts.getOrDefault(event.itemId, 0);
        if (oldCount > 0) {
            sorted.remove(new ItemCount(event.itemId, oldCount));
        }
        int newCount = oldCount + 1;
        counts.put(event.itemId, newCount);
        sorted.add(new ItemCount(event.itemId, newCount));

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
            int oldCount = counts.get(old.itemId);
            sorted.remove(new ItemCount(old.itemId, oldCount));

            int remaining = oldCount - 1;
            if (remaining <= 0) {
                counts.remove(old.itemId);
            } else {
                counts.put(old.itemId, remaining);
                sorted.add(new ItemCount(old.itemId, remaining));
            }
        }
    }

    @Override
    public List<ItemCount> topK(int k) {
        if (k <= 0 || sorted.isEmpty()) {
            return Collections.emptyList();
        }
        List<ItemCount> result = new ArrayList<>(Math.min(k, sorted.size()));
        for (ItemCount ic : sorted) {
            result.add(ic);
            if (result.size() == k) {
                break;
            }
        }
        return result;
    }

    @Override
    public String getName() {
        return "TreeSetEngine";
    }
}