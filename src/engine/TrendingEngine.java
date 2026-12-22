package engine;

import model.Event;
import model.ItemCount;

import java.util.List;

public interface TrendingEngine {
    void reset(long windowSize);
    void push(Event event);
    void advanceTime(long t);
    List<ItemCount> topK(int k);
    String getName();
}