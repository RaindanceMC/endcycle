package de.raindancer.modules.endcycle.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class CycleScheduleTest {

    private static final CycleSchedule FIRST_SATURDAY = new CycleSchedule(DayOfWeek.SATURDAY, 1, LocalTime.of(18, 0));

    private static Instant german(String local) {
        return CycleSchedule.parseGerman(local).orElseThrow();
    }

    @Test
    @DisplayName("the first Saturday of the month at 18:00 German time, winter and summer")
    void firstSaturday() {
        assertThat(FIRST_SATURDAY.next(german("2026-12-04T12:00"))).isEqualTo(Instant.parse("2026-12-05T17:00:00Z"));
        assertThat(FIRST_SATURDAY.next(german("2026-12-05T18:00"))).isEqualTo(Instant.parse("2027-01-02T17:00:00Z"));
        assertThat(FIRST_SATURDAY.next(german("2027-06-01T00:00"))).isEqualTo(Instant.parse("2027-06-05T16:00:00Z"));
    }

    @Test
    @DisplayName("strictly after: the moment itself is not its own next")
    void strictlyAfter() {
        Instant at = german("2026-12-05T18:00");
        assertThat(FIRST_SATURDAY.next(at.minusSeconds(1))).isEqualTo(at);
        assertThat(FIRST_SATURDAY.next(at)).isAfter(at);
    }

    @Test
    @DisplayName("a month whose first Saturday is the 1st, and the last weekday of a month")
    void edges() {
        assertThat(FIRST_SATURDAY.next(german("2027-04-30T20:00"))).isEqualTo(german("2027-05-01T18:00"));
        CycleSchedule lastFriday = new CycleSchedule(DayOfWeek.FRIDAY, -1, LocalTime.of(20, 30));
        assertThat(lastFriday.next(german("2026-12-01T00:00"))).isEqualTo(german("2026-12-25T20:30"));
    }

    @Test
    @DisplayName("settings that make no sense fall back to the first Saturday at 18:00")
    void sane() {
        CycleSchedule read = CycleSchedule.of("someday", 9, "late");
        assertThat(read).isEqualTo(FIRST_SATURDAY);
        assertThat(CycleSchedule.of("friday", -1, "20:30"))
                .isEqualTo(new CycleSchedule(DayOfWeek.FRIDAY, -1, LocalTime.of(20, 30)));
    }

    @Test
    @DisplayName("shown in German")
    void shown() {
        assertThat(CycleSchedule.when(german("2026-12-05T18:00"))).isEqualTo("Sa 05.12.2026, 18:00");
    }
}
