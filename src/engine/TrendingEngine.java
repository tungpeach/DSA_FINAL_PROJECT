package engine;

import model.Event;
import model.ItemCount;
import java.util.List;

public interface TrendingEngine {
    void push(Event event);
    void advanceTime(long currentTime);
    List<ItemCount> topK(int k);
    void reset(long windowSize);
    String getName();
}