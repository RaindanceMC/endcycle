package de.raindancer.modules.endcycle.model;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Where the End stands, as kept on disk.
 *
 * @param cycle     how many resets have happened; eggs are stamped with it
 * @param resetting whether a reset was begun and not finished, so a restart finishes it
 * @param lastReset when the last one finished, null before the first
 * @param since     when the module first ran here; the first reset is the first scheduled time after it
 * @param eggFormed whether the dragon has laid this month's egg
 * @param eggs      where this month's eggs were last seen placed, {@code world;x;y;z}
 */
public record CycleState(int cycle, boolean resetting, Instant lastReset, Instant since, boolean eggFormed,
                         Set<String> eggs) {

    public CycleState {
        eggs = new LinkedHashSet<>(eggs == null ? Set.of() : eggs);
    }

    public CycleState withSince(Instant value) {
        return new CycleState(cycle, resetting, lastReset, value, eggFormed, eggs);
    }

    /** A new month: counted up, under way, nothing laid or placed yet. */
    public CycleState begun() {
        return new CycleState(cycle + 1, true, lastReset, since, false, Set.of());
    }

    public CycleState finished(Instant at) {
        return new CycleState(cycle, false, at, since, eggFormed, eggs);
    }

    public CycleState withEggFormed() {
        return new CycleState(cycle, resetting, lastReset, since, true, eggs);
    }

    public CycleState withEggs(Set<String> value) {
        return new CycleState(cycle, resetting, lastReset, since, eggFormed, value);
    }
}
