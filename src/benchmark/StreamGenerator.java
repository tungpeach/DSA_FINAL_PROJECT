package benchmark;

import model.Event;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class StreamGenerator {

    // Uniform random distribution across all distinct items
    public static List<Event> generateUniform(int count, int distinctItems, long seed) {
        Random rng = new Random(seed);
        List<Event> events = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String item = "item_" + rng.nextInt(distinctItems);
            events.add(new Event(i + 1, item));
        }
        return events;
    }

    // Bursty pattern: short spikes where a few items dominate
    public static List<Event> generateBursty(int count, int distinctItems, long seed) {
        Random rng = new Random(seed);
        List<Event> events = new ArrayList<>(count);
        int burstLength = Math.max(100, count / 20);
        int hotItem = 0;

        for (int i = 0; i < count; i++) {
            if (i % burstLength == 0) {
                hotItem = rng.nextInt(distinctItems);
            }
            String item;
            if (rng.nextDouble() < 0.70) {
                // 70% of traffic hits a small cluster around hotItem
                item = "item_" + ((hotItem + rng.nextInt(Math.min(5, distinctItems))) % distinctItems);
            } else {
                item = "item_" + rng.nextInt(distinctItems);
            }
            events.add(new Event(i + 1, item));
        }
        return events;
    }

    // Hotspot-shifting: the top trending items periodically shift to a new group
    public static List<Event> generateHotspotShifting(int count, int distinctItems, long seed) {
        Random rng = new Random(seed);
        List<Event> events = new ArrayList<>(count);
        int phaseLength = Math.max(500, count / 5);
        int hotspotBase = 0;

        for (int i = 0; i < count; i++) {
            if (i > 0 && i % phaseLength == 0) {
                hotspotBase = (hotspotBase + Math.max(1, distinctItems / 5)) % distinctItems;
            }
            String item;
            if (rng.nextDouble() < 0.65) {
                int hotCount = Math.min(10, distinctItems);
                item = "item_" + ((hotspotBase + rng.nextInt(hotCount)) % distinctItems);
            } else {
                item = "item_" + rng.nextInt(distinctItems);
            }
            events.add(new Event(i + 1, item));
        }
        return events;
    }
}