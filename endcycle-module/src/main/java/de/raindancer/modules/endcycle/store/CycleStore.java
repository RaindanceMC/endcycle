package de.raindancer.modules.endcycle.store;

import de.raindancer.core.data.store.YamlStore;
import de.raindancer.core.platform.log.Log;
import de.raindancer.core.platform.log.LogChannel;
import de.raindancer.modules.endcycle.model.CycleState;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;

/** Which month the End is in, whether a reset is under way, and where this month's eggs are. */
public final class CycleStore {

    private static final LogChannel log = Log.of("endcycle");

    private final YamlStore store;

    public CycleStore(Path dataFolder) {
        this.store = new YamlStore(dataFolder.resolve("endcycle.yml"));
    }

    public Path file() {
        return store.file();
    }

    /** A missing or unreadable file is a fresh start, named in the log when it was unreadable. */
    public CycleState load() {
        YamlConfiguration yaml = store.read();
        if (!store.problems().isEmpty()) {
            log.warn("endcycle.yml could not be read, starting from month 0: {}", store.problems());
        }
        return new CycleState(
                Math.max(0, yaml.getInt("cycle", 0)),
                yaml.getBoolean("resetting", false),
                time(yaml.getString("last-reset")),
                time(yaml.getString("since")),
                yaml.getBoolean("egg-formed", false),
                new LinkedHashSet<>(yaml.getStringList("eggs")));
    }

    /** @return whether it reached the disk */
    public boolean save(CycleState state) {
        return store.write(yaml -> {
            yaml.set("cycle", state.cycle());
            yaml.set("resetting", state.resetting());
            yaml.set("last-reset", text(state.lastReset()));
            yaml.set("since", text(state.since()));
            yaml.set("egg-formed", state.eggFormed());
            yaml.set("eggs", List.copyOf(state.eggs()));
        });
    }

    private static String text(Instant at) {
        return at == null ? null : at.toString();
    }

    private static Instant time(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(text);
        } catch (DateTimeParseException unreadable) {
            log.warn("'{}' in endcycle.yml is not a time; ignored.", text);
            return null;
        }
    }
}
