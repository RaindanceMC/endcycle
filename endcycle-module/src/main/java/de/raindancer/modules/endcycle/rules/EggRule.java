package de.raindancer.modules.endcycle.rules;

import java.util.Optional;
import java.util.Set;

/**
 * Which dragon egg is this month's and which is left over from an earlier one. Pure; the listeners and the
 * sweeper ask before they remove or stamp anything.
 *
 * <p>Cycle 0 is the time before the first reset. Nothing is old then: eggs from before the module was installed
 * cannot be told apart from new ones, and they go with the first reset like every other.
 */
public final class EggRule implements IEndCycleRule {

    /** An egg item, by the cycle stamped on it (null: none). */
    public boolean itemIsOld(Integer stamp, int cycle) {
        return cycle > 0 && (stamp == null || stamp < cycle);
    }

    /**
     * A placed egg, by where it is.
     *
     * @param known      the places eggs were seen arriving at this month
     * @param onPortal   whether it sits on the exit portal, where the dragon lays it
     */
    public boolean blockIsOld(String place, Set<String> known, boolean onPortal, int cycle) {
        return cycle > 0 && !onPortal && !known.contains(place);
    }

    /** A chunk, by the cycle it was last swept in (null: never). */
    public boolean chunkNeedsSweep(Integer swept, int cycle) {
        return cycle > 0 && (swept == null || swept < cycle);
    }

    /** The stamp an egg item gets when it appears in the world: this month's if it had none. */
    public Optional<Integer> stampFor(Integer stamp, int cycle) {
        return stamp == null ? Optional.of(cycle) : Optional.empty();
    }

    /** Whether the dragon may lay an egg now. */
    public boolean eggMayForm(boolean alreadyFormedThisMonth) {
        return !alreadyFormedThisMonth;
    }
}
