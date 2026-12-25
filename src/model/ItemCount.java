package model;

import java.util.Objects;

public class ItemCount {
    public final String itemId;
    public final int count;

    public ItemCount(String itemId, int count) {
        this.itemId = itemId;
        this.count = count;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ItemCount other)) return false;
        return this.count == other.count && Objects.equals(this.itemId, other.itemId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(itemId, count);
    }

    @Override
    public String toString() {
        return itemId + ":" + count;
    }
}