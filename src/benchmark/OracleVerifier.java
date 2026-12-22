package benchmark;

import engine.TrendingEngine;
import model.Event;
import model.ItemCount;

import java.util.List;

public class OracleVerifier {

    public static boolean verifyExampleCase(TrendingEngine engine) {
        engine.reset(5);
        String[] seq = {"A", "B", "A", "C", "A"};
        for (int i = 0; i < seq.length; i++) {
            engine.push(new Event(i + 1, seq[i]));
        }

        List<ItemCount> step1 = engine.topK(2);
        List<ItemCount> expected1 = List.of(new ItemCount("A", 3), new ItemCount("B", 1));
        if (!step1.equals(expected1)) {
            System.out.println("FAIL [Example Step 1] " + engine.getName()
                    + ": expected " + expected1 + ", got " + step1);
            return false;
        }

        engine.push(new Event(6, "C"));
        List<ItemCount> step2 = engine.topK(2);
        List<ItemCount> expected2 = List.of(new ItemCount("A", 2), new ItemCount("C", 2));
        if (!step2.equals(expected2)) {
            System.out.println("FAIL [Example Step 2] " + engine.getName()
                    + ": expected " + expected2 + ", got " + step2);
            return false;
        }

        System.out.println("PASS [Example Case] " + engine.getName());
        return true;
    }

    public static boolean verifyEdgeCases(TrendingEngine engine) {
        engine.reset(5);
        if (!engine.topK(3).isEmpty()) {
            System.out.println("FAIL [Empty Window] " + engine.getName());
            return false;
        }

        engine.push(new Event(10, "B"));
        engine.push(new Event(10, "A"));
        engine.push(new Event(10, "B"));
        List<ItemCount> sameTs = engine.topK(5);
        List<ItemCount> expectedSameTs = List.of(new ItemCount("B", 2), new ItemCount("A", 1));
        if (!sameTs.equals(expectedSameTs)) {
            System.out.println("FAIL [Duplicate Timestamp / k > U] " + engine.getName()
                    + ": expected " + expectedSameTs + ", got " + sameTs);
            return false;
        }

        engine.advanceTime(15);
        if (!engine.topK(3).isEmpty()) {
            System.out.println("FAIL [Zero Frequency / Full Expiration] " + engine.getName());
            return false;
        }

        engine.push(new Event(16, "A"));
        List<ItemCount> reinsert = engine.topK(3);
        if (!reinsert.equals(List.of(new ItemCount("A", 1)))) {
            System.out.println("FAIL [Reinsert After Zero] " + engine.getName());
            return false;
        }

        System.out.println("PASS [Edge Cases] " + engine.getName());
        return true;
    }

    public static boolean verifyAgainstOracle(TrendingEngine oracle, TrendingEngine candidate,
                                              List<Event> stream, long windowSize, int k) {
        oracle.reset(windowSize);
        candidate.reset(windowSize);

        for (int i = 0; i < stream.size(); i++) {
            Event e = stream.get(i);
            oracle.push(e);
            candidate.push(e);

            List<ItemCount> expected = oracle.topK(k);
            List<ItemCount> actual = candidate.topK(k);
            if (!expected.equals(actual)) {
                System.out.println("FAIL [Step " + i + "] " + candidate.getName()
                        + " at t=" + e.timestamp + ", item=" + e.itemId);
                System.out.println("  Expected: " + expected);
                System.out.println("  Actual  : " + actual);
                return false;
            }
        }

        long endTime = stream.get(stream.size() - 1).timestamp + windowSize + 10;
        oracle.advanceTime(endTime);
        candidate.advanceTime(endTime);
        if (!oracle.topK(k).equals(candidate.topK(k))) {
            System.out.println("FAIL [Final Expiration] " + candidate.getName());
            return false;
        }

        System.out.println("PASS [Oracle Match] " + candidate.getName()
                + " (" + stream.size() + " steps, w=" + windowSize + ", k=" + k + ")");
        return true;
    }

    public static void verifyAll(TrendingEngine candidate) {
        TrendingEngine oracle = new ReferenceOracle(60);
        verifyExampleCase(candidate);
        verifyEdgeCases(candidate);

        List<Event> uniform = StreamGenerator.generateUniform(2_000, 50, 42L);
        List<Event> bursty = StreamGenerator.generateBursty(2_000, 50, 42L);
        List<Event> hotspot = StreamGenerator.generateHotspotShifting(2_000, 50, 42L);

        verifyAgainstOracle(oracle, candidate, uniform, 100, 5);
        verifyAgainstOracle(oracle, candidate, bursty, 100, 5);
        verifyAgainstOracle(oracle, candidate, hotspot, 250, 10);
    }

    public static void main(String[] args) {
        verifyAll(new ReferenceOracle(60));
        verifyAll(new engine.TreeSetEngine(60));
        verifyAll(new engine.LazyHeapEngine(60));
    }
}