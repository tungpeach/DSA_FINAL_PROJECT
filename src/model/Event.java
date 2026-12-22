package model;

public class Event {
    public final long timestamp;
    public final String itemId;

    public Event(long timestamp, String itemId) {
        this.timestamp = timestamp;
        this.itemId = itemId;
    }

    @Override
    public String toString() {
        return "(" + timestamp + ", " + itemId + ")";
    }
}