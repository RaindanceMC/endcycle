package de.raindancer.modules.endcycle.service;

import de.raindancer.core.platform.log.Log;
import de.raindancer.modules.endcycle.EndCycleSettings;
import de.raindancer.modules.endcycle.model.CycleSchedule;
import de.raindancer.modules.endcycle.rules.EggRule;
import de.raindancer.modules.endcycle.store.CycleStore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class EndCycleServiceTest {

    private static final Instant INSTALLED = CycleSchedule.parseGerman("2026-12-04T22:00").orElseThrow();
    private static final Instant FIRST = CycleSchedule.parseGerman("2026-12-05T18:00").orElseThrow();

    @TempDir
    Path folder;

    private EndCycleService service(Instant now) {
        EndCycleService service = new EndCycleService(new CycleStore(folder), new EggRule(), Log.of("endcycle-test"),
                EndCycleSettings.DEFAULTS);
        service.load(now);
        return service;
    }

    @Test
    @DisplayName("a fresh install waits for the next scheduled time rather than resetting at once")
    void freshInstallWaits() {
        EndCycleService service = service(INSTALLED);
        assertThat(service.cycle()).isZero();
        assertThat(service.nextReset()).isEqualTo(FIRST);
        assertThat(service.due(INSTALLED)).isFalse();
        assertThat(service.due(FIRST)).isTrue();
        assertThat(service(INSTALLED.plus(Duration.ofDays(40))).nextReset()).as("install time is kept").isEqualTo(FIRST);
    }

    @Test
    @DisplayName("a reset counts the month up, forgets this month's eggs, and the next one is a month later")
    void aWholeReset() {
        EndCycleService service = service(INSTALLED);
        service.eggArrived("world;1;2;3");
        service.eggFormed();

        assertThat(service.begin()).isTrue();
        assertThat(service.cycle()).isEqualTo(1);
        assertThat(service.resetting()).isTrue();
        assertThat(service.knownEggs()).isEmpty();
        assertThat(service.eggMayForm()).isTrue();
        assertThat(service.due(FIRST.plusSeconds(5))).as("not twice while running").isFalse();
        assertThat(service.refusesEntry(false)).isTrue();
        assertThat(service.refusesEntry(true)).isFalse();

        assertThat(service.finish(FIRST.plusSeconds(90))).isTrue();
        assertThat(service.resetting()).isFalse();
        assertThat(service.nextReset()).isEqualTo(CycleSchedule.parseGerman("2027-01-02T18:00").orElseThrow());
        assertThat(service.due(FIRST.plus(Duration.ofDays(3)))).isFalse();
    }

    @Test
    @DisplayName("a server that went down mid-reset finishes it after the restart, without counting twice")
    void resumesAfterACrash() {
        EndCycleService service = service(INSTALLED);
        service.begin();

        EndCycleService restarted = service(FIRST.plusSeconds(600));
        assertThat(restarted.resetting()).isTrue();
        assertThat(restarted.cycle()).isEqualTo(1);
    }

    @Test
    @DisplayName("eggs are tracked as they move, and the dragon lays one egg per month")
    void eggs() {
        EndCycleService service = service(INSTALLED);
        service.begin();
        service.finish(FIRST);

        service.eggArrived("world_the_end;0;65;0");
        service.eggMoved("world_the_end;0;65;0", "world_the_end;7;70;-3");
        assertThat(service.knownEggs()).containsExactly("world_the_end;7;70;-3");
        assertThat(service.blockIsOld("world_the_end;7;70;-3", false)).isFalse();
        assertThat(service.blockIsOld("world_the_end;9;70;-3", false)).isTrue();
        service.eggLeft("world_the_end;7;70;-3");
        assertThat(service.knownEggs()).isEmpty();

        assertThat(service.eggMayForm()).isTrue();
        service.eggFormed();
        assertThat(service.eggMayForm()).isFalse();
        assertThat(service(FIRST).eggMayForm()).as("remembered").isFalse();
    }

    @Test
    @DisplayName("switched off, it is never due, and a broken file starts from a clean state")
    void offAndBroken() throws Exception {
        EndCycleService service = service(INSTALLED);
        service.settings(EndCycleSettings.DEFAULTS.withEnabled(false));
        assertThat(service.due(FIRST.plusSeconds(1))).isFalse();

        Files.writeString(new CycleStore(folder).file(), "cycle: [not a number\n");
        assertThat(service(INSTALLED).cycle()).isZero();
    }
}
