package com.samherbst.weighttracker.data;

import java.time.LocalDate;
import java.util.Objects;

/**
 * One weight measurement. Immutable: the original class had setters nothing used, and an
 * immutable value is safe to hand from the background database thread to the UI thread.
 */
public final class WeightEntry {

    private final long id;
    private final LocalDate date;
    private final double weight;

    public WeightEntry(long id, LocalDate date, double weight) {
        this.id = id;
        this.date = Objects.requireNonNull(date, "date");
        this.weight = weight;
    }

    public long getId() {
        return id;
    }

    public LocalDate getDate() {
        return date;
    }

    public double getWeight() {
        return weight;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof WeightEntry)) {
            return false;
        }
        WeightEntry other = (WeightEntry) o;
        return id == other.id && Double.compare(weight, other.weight) == 0 && date.equals(other.date);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, date, weight);
    }
}
