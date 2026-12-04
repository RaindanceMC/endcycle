package de.raindancer.modules.endcycle.service;

import de.raindancer.core.platform.log.LogChannel;
import de.raindancer.modules.endcycle.EndCycleSettings;
import de.raindancer.modules.endcycle.model.CycleState;
import de.raindancer.modules.endcycle.rules.EggRule;
import de.raindancer.modules.endcycle.store.CycleStore;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The month the End is in, kept in memory and written behind. Safe from any thread.
 *
 * <p>{@link #begin()} and {@link #finish(Instant)} write before they return, because what follows them is
 * destructive and a restart has to know it was under way: call them off the world's thread. Everything about
 * eggs is written behind through {@link #writeWith}, since listeners on the world's thread report it.
 */
public final class EndCycleService implements IEndCycleService {

    private final CycleStore store;
    private final EggRule rule;
    private final LogChannel log;
    private volatile EndCycleSettings settings;
    private volatile Consumer<Runnable> writer = Runnable::run;
    private CycleState state;

    public EndCycleService(CycleStore store, EggRule rule, LogChannel log, EndCycleSettings settings) {
        this.store = store;
        this.rule = rule;
        this.log = log;
        this.settings = settings;
    }

    @Override
    public void settings(EndCycleSettings value) {
        settings = value;
    }

    /** Where later egg writes run, so a listener never waits on the database. */
    public void writeWith(Consumer<Runnable> value) {
        writer = value == null ? Runnable::run : value;
    }

    public synchronized void load(Instant now) {
        state = store.load();
        if (state.since() == null) {
            state = state.withSince(now);
            store.save(state);
        }
    }

    public synchronized int cycle() {
        return state.cycle();
    }

    public synchronized boolean resetting() {
        return state.resetting();
    }

    public synchronized Instant lastReset() {
        return state.lastReset();
    }

    public synchronized Instant nextReset() {
        Instant from = state.lastReset() != null ? state.lastReset() : state.since();
        return settings.schedule().next(from);
    }

    public boolean enabled() {
        return settings.enabled();
    }

    public synchronized boolean due(Instant now) {
        return settings.enabled() && !state.resetting() && !now.isBefore(nextReset());
    }

    /** Starts a new month. @return whether it was written; nothing may be touched when it was not */
    public synchronized boolean begin() {
        CycleState begun = state.begun();
        if (!store.save(begun)) {
            log.error("The new month could not be written, so the End was left as it is.");
            return false;
        }
        state = begun;
        return true;
    }

    /** @return whether it was written */
    public synchronized boolean finish(Instant at) {
        state = state.finished(at);
        return store.save(state);
    }

    public synchronized boolean refusesEntry(boolean bypass) {
        return state.resetting() && !bypass;
    }

    // ------------------------------------------------------------------ eggs

    public synchronized Set<String> knownEggs() {
        return Set.copyOf(state.eggs());
    }

    public synchronized void eggArrived(String place) {
        changeEggs(eggs -> eggs.add(place));
    }

    public synchronized void eggLeft(String place) {
        changeEggs(eggs -> eggs.remove(place));
    }

    public synchronized void eggMoved(String from, String to) {
        changeEggs(eggs -> {
            eggs.remove(from);
            eggs.add(to);
        });
    }

    public synchronized boolean eggMayForm() {
        return rule.eggMayForm(state.eggFormed());
    }

    public synchronized void eggFormed() {
        state = state.withEggFormed();
        persist();
    }

    public synchronized boolean blockIsOld(String place, boolean onPortal) {
        return rule.blockIsOld(place, state.eggs(), onPortal, state.cycle());
    }

    private void changeEggs(Consumer<Set<String>> change) {
        Set<String> eggs = new LinkedHashSet<>(state.eggs());
        change.accept(eggs);
        state = state.withEggs(eggs);
        persist();
    }

    private void persist() {
        CycleState snapshot = state;
        writer.accept(() -> {
            if (!store.save(snapshot)) {
                log.warn("Could not write endcycle.yml; it is kept in memory and written with the next change.");
            }
        });
    }
}
