package benchmark;

import model.Event;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class StreamGenerator {

    public static List<Event> generateUniform(int totalEvents, int distinctItems, long seed) {
        Random rand = new Random(seed);
        List<Event> events = new ArrayList<>(totalEvents);
        long time = 0;

        for (int i = 0; i < totalEvents; i++) {
            time += rand.nextInt(3);
            String item = "item_" + rand.nextInt(distinctItems);
            events.add(new Event(time, item));
        }
        return events;
    }

    public static List<Event> generateBursty(int totalEvents, int distinctItems, long seed) {
        Random rand = new Random(seed);
        List<Event> events = new ArrayList<>(totalEvents);
        long time = 0;

        for (int i = 0; i < totalEvents; i++) {
            time += rand.nextInt(3);
            boolean burst1 = (i >= totalEvents * 0.25 && i <= totalEvents * 0.35);
            boolean burst2 = (i >= totalEvents * 0.65 && i <= totalEvents * 0.75);

            String item;
            if (burst1 && rand.nextDouble() < 0.65) {
                item = "burst_sports";
            } else if (burst2 && rand.nextDouble() < 0.65) {
                item = "burst_music";
            } else {
                item = "item_" + rand.nextInt(distinctItems);
            }
            events.add(new Event(time, item));
        }
        return events;
    }

    public static List<Event> generateHotspotShifting(int totalEvents, int distinctItems, long seed) {
        Random rand = new Random(seed);
        List<Event> events = new ArrayList<>(totalEvents);
        long time = 0;

        int phases = 5;
        int phaseSize = Math.max(1, totalEvents / phases);
        int hotGroupSize = Math.min(10, Math.max(1, distinctItems / 10));

        for (int i = 0; i < totalEvents; i++) {
            time += rand.nextInt(3);
            int currentPhase = Math.min(phases - 1, i / phaseSize);
            int hotStart = (currentPhase * hotGroupSize) % distinctItems;

            String item;
            if (rand.nextDouble() < 0.7) {
                int id = (hotStart + rand.nextInt(hotGroupSize)) % distinctItems;
                item = "item_" + id;
            } else {
                item = "item_" + rand.nextInt(distinctItems);
            }
            events.add(new Event(time, item));
        }
        return events;
    }

    public static List<Event> generateDemoTopics(int totalEvents, long seed) {
        Random rand = new Random(seed);
        String[] topics = {"music", "sports", "news", "tech", "gaming"};
        List<Event> events = new ArrayList<>(totalEvents);
        long time = 0;

        for (int i = 0; i < totalEvents; i++) {
            time += 1;
            String item;
            if (i >= totalEvents * 0.3 && i <= totalEvents * 0.55 && rand.nextDouble() < 0.7) {
                item = "sports";
            } else {
                item = topics[rand.nextInt(topics.length)];
            }
            events.add(new Event(time, item));
        }
        return events;
    }

    public static void saveToCsv(List<Event> events, String filePath) throws IOException {
        File file = new File(filePath);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write("timestamp,itemId\n");
            for (Event e : events) {
                writer.write(e.timestamp + "," + e.itemId + "\n");
            }
        }
    }

    public static List<Event> loadFromCsv(String filePath) throws IOException {
        List<Event> events = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            reader.readLine();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] parts = line.split(",");
                if (parts.length == 2) {
                    long ts = Long.parseLong(parts[0].trim());
                    String id = parts[1].trim();
                    events.add(new Event(ts, id));
                }
            }
        }
        return events;
    }

    public static void main(String[] args) throws IOException {
        List<Event> demo = generateDemoTopics(500, 42L);
        saveToCsv(demo, "data/demo_topics.csv");

        List<Event> loaded = loadFromCsv("data/demo_topics.csv");
        System.out.println("Saved and loaded events: " + loaded.size());
    }
}