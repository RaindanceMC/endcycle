package de.raindancer.modules.endcycle.model;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;
import java.util.Optional;

/**
 * When the End starts over: the n-th given weekday of every month at a time, German time.
 *
 * @param week 1 to 4 for the first to fourth such weekday, -1 for the last one in the month
 */
public record CycleSchedule(DayOfWeek day, int week, LocalTime time) {

    public static final ZoneId GERMANY = ZoneId.of("Europe/Berlin");
    public static final CycleSchedule DEFAULT = new CycleSchedule(DayOfWeek.SATURDAY, 1, LocalTime.of(18, 0));

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EE dd.MM.yyyy, HH:mm", Locale.GERMAN)
            .withZone(GERMANY);

    /** From the settings as typed; whatever does not read falls back to the default on its own. */
    public static CycleSchedule of(String day, int week, String time) {
        DayOfWeek parsedDay = DEFAULT.day();
        try {
            parsedDay = DayOfWeek.valueOf(day == null ? "" : day.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            // keeps the default day
        }
        int parsedWeek = (week >= 1 && week <= 4) || week == -1 ? week : DEFAULT.week();
        LocalTime parsedTime = DEFAULT.time();
        try {
            parsedTime = LocalTime.parse(time == null ? "" : time.strip());
        } catch (DateTimeParseException unknown) {
            // keeps the default time
        }
        return new CycleSchedule(parsedDay, parsedWeek, parsedTime);
    }

    /** The first moment strictly after {@code after}. */
    public Instant next(Instant after) {
        YearMonth month = YearMonth.from(after.atZone(GERMANY));
        for (int ahead = 0; ahead < 3; ahead++) {
            Instant candidate = in(month.plusMonths(ahead));
            if (candidate.isAfter(after)) {
                return candidate;
            }
        }
        throw new IllegalStateException("no " + this + " within three months of " + after);
    }

    private Instant in(YearMonth month) {
        LocalDate first = month.atDay(1);
        LocalDate date = week == -1
                ? first.with(TemporalAdjusters.lastInMonth(day))
                : first.with(TemporalAdjusters.dayOfWeekInMonth(week, day));
        return LocalDateTime.of(date, time).atZone(GERMANY).toInstant();
    }

    /** {@code Sa 05.12.2026, 18:00}. */
    public static String when(Instant at) {
        // The JDK abbreviates German weekdays with a full stop ("Sa."), which reads oddly before a date.
        return WHEN.format(at).replaceFirst("^(\\p{L}+)\\.", "$1");
    }

    /** {@code 2026-12-05T18:00} is German time; one with an offset or {@code Z} is taken as written. */
    public static Optional<Instant> parseGerman(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String raw = text.strip();
        try {
            return Optional.of(OffsetDateTime.parse(raw).toInstant());
        } catch (DateTimeParseException noOffset) {
            try {
                return Optional.of(LocalDateTime.parse(raw).atZone(GERMANY).toInstant());
            } catch (DateTimeParseException notATime) {
                return Optional.empty();
            }
        }
    }
}
