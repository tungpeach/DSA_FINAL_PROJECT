package benchmark;

import engine.TrendingEngine;
import model.Event;
import engine.LazyHeapEngine;
import engine.TreeSetEngine;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;

public class BenchmarkRunner {

    public static String runExperiment(String expName, TrendingEngine engine, String workloadName,
                                       List<Event> events, int distinctItems,
                                       long windowSize, int k, int queryEvery) {
        engine.reset(windowSize);
        int warmup = Math.min(10_000, events.size());
        for (int i = 0; i < warmup; i++) {
            engine.push(events.get(i));
            if ((i + 1) % queryEvery == 0) {
                engine.topK(k);
            }
        }

        engine.reset(windowSize);
        long memBefore = measureUsedMemoryBytes();

        long totalPushNs = 0;
        List<Long> queryLatenciesNs = new ArrayList<>();
        long wallStart = System.nanoTime();

        for (int i = 0; i < events.size(); i++) {
            long t0 = System.nanoTime();
            engine.push(events.get(i));
            long t1 = System.nanoTime();
            totalPushNs += (t1 - t0);

            if ((i + 1) % queryEvery == 0) {
                long q0 = System.nanoTime();
                engine.topK(k);
                long q1 = System.nanoTime();
                queryLatenciesNs.add(q1 - q0);
            }
        }

        long totalWallMs = (System.nanoTime() - wallStart) / 1_000_000;
        long memAfter = measureUsedMemoryBytes();
        double estRamMb = Math.max(0L, memAfter - memBefore) / (1024.0 * 1024.0);

        double throughput = events.size() / (totalPushNs / 1e9);

        Collections.sort(queryLatenciesNs);
        double avgTopKUs = queryLatenciesNs.stream()
                .mapToLong(Long::longValue)
                .average()
                .orElse(0.0) / 1000.0;
        int p95Idx = Math.max(0, Math.min(queryLatenciesNs.size() - 1,
                (int) Math.ceil(0.95 * queryLatenciesNs.size()) - 1));
        double p95TopKUs = queryLatenciesNs.isEmpty() ? 0.0 : queryLatenciesNs.get(p95Idx) / 1000.0;

        return String.format(Locale.US, "%s,%s,%s,%d,%d,%d,%d,%.2f,%.3f,%.3f,%.2f,%d",
                expName, engine.getName(), workloadName, events.size(), distinctItems,
                windowSize, k, throughput, avgTopKUs, p95TopKUs, estRamMb, totalWallMs);
    }

    private static long measureUsedMemoryBytes() {
        System.gc();
        try {
            Thread.sleep(30);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        Runtime rt = Runtime.getRuntime();
        return rt.totalMemory() - rt.freeMemory();
    }

    public static void writeCsv(List<String> rows, String filePath) throws IOException {
        File file = new File(filePath);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write("Experiment,Engine,Workload,Events,DistinctItems,WindowSize,K,"
                    + "Throughput_EvPerSec,AvgTopK_us,P95TopK_us,EstRAM_MB,TotalTime_ms\n");
            for (String row : rows) {
                writer.write(row + "\n");
            }
        }
    }

    public static void runFullSuite(List<TrendingEngine> engines, String outputCsv) throws IOException {
        List<String> rows = new ArrayList<>();

        int[] distinctSizes = {100, 1_000, 10_000, 50_000};
        for (int u : distinctSizes) {
            List<Event> stream = StreamGenerator.generateUniform(200_000, u, 42L);
            for (TrendingEngine engine : engines) {
                String row = runExperiment("Exp1_DistinctItems", engine, "Uniform",
                        stream, u, 20_000, 10, 1_000);
                rows.add(row);
                System.out.println(row);
            }
        }

        List<Event> replayStream = StreamGenerator.generateBursty(300_000, 5_000, 42L);
        long[] windowSizes = {5_000, 50_000, 150_000};
        for (long w : windowSizes) {
            for (TrendingEngine engine : engines) {
                String row = runExperiment("Exp2_WindowSize", engine, "Bursty",
                        replayStream, 5_000, w, 10, 1_000);
                rows.add(row);
                System.out.println(row);
            }
        }

        Map<String, List<Event>> workloads = new LinkedHashMap<>();
        workloads.put("Uniform", StreamGenerator.generateUniform(300_000, 5_000, 42L));
        workloads.put("Bursty", StreamGenerator.generateBursty(300_000, 5_000, 42L));
        workloads.put("HotspotShifting", StreamGenerator.generateHotspotShifting(300_000, 5_000, 42L));
        for (Map.Entry<String, List<Event>> entry : workloads.entrySet()) {
            for (TrendingEngine engine : engines) {
                String row = runExperiment("Exp3_Workloads", engine, entry.getKey(),
                        entry.getValue(), 5_000, 30_000, 10, 1_000);
                rows.add(row);
                System.out.println(row);
            }
        }

        int[] eventCounts = {100_000, 500_000, 1_000_000};
        for (int n : eventCounts) {
            List<Event> stream = StreamGenerator.generateHotspotShifting(n, 2_000, 42L);
            for (TrendingEngine engine : engines) {
                String row = runExperiment("Exp4_Scalability", engine, "HotspotShifting",
                        stream, 2_000, 30_000, 10, 5_000);
                rows.add(row);
                System.out.println(row);
            }
        }

        writeCsv(rows, outputCsv);
        System.out.println("Saved benchmark results to: " + outputCsv);
    }

    public static void main(String[] args) throws IOException {
        List<TrendingEngine> engines = List.of(
                new ReferenceOracle(60),
                new TreeSetEngine(60),
                new LazyHeapEngine(60)
        );
        runFullSuite(engines, "results/benchmark_results.csv");
    }
}