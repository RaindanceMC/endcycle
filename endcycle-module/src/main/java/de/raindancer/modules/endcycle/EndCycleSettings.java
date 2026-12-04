package de.raindancer.modules.endcycle;

import de.raindancer.core.data.settings.Describe;
import de.raindancer.core.data.settings.In;
import de.raindancer.core.data.settings.Key;
import de.raindancer.core.data.settings.Settings;
import de.raindancer.core.data.settings.Title;
import de.raindancer.core.data.settings.Topic;
import de.raindancer.modules.endcycle.model.CycleSchedule;
import org.bukkit.Material;

/** When the End starts over, how much of it, and which worlds are meant. */
@Settings(id = "endcycle", topics = {
        @Topic(path = "endcycle", title = "End Cycle", icon = Material.DRAGON_EGG),
})
public record EndCycleSettings(

        @In("endcycle") @Title("Monthly reset")
        @Describe("Whether the End starts over by itself every month. Off, it only starts over by command.")
        @Key("enabled")
        boolean enabled,

        @In("endcycle") @Title("Weekday")
        @Describe("Which weekday of the month, in English: MONDAY to SUNDAY.")
        @Key("day")
        String day,

        @In("endcycle") @Title("Which one in the month")
        @Describe("1 to 4 for the first to the fourth such weekday of the month, -1 for the last.")
        @Key("week")
        int week,

        @In("endcycle") @Title("Time")
        @Describe("German time, like 18:00.")
        @Key("time")
        String time,

        @In("endcycle") @Title("Island radius")
        @Describe("How far around the exit portal the island is rebuilt, in blocks, 100 to 400. The pillars "
                + "stand within 43, the gateways at 96, the outer islands begin at 1000.")
        @Key("radius")
        int radius,

        @In("endcycle") @Title("The End's world name")
        @Key("end-world")
        String endWorld,

        @In("endcycle") @Title("The overworld's world name")
        @Describe("Where players on the island are sent while it is rebuilt.")
        @Key("overworld-world")
        String overworldWorld) {

    public EndCycleSettings {
        day = day == null || day.isBlank() ? "SATURDAY" : day;
        time = time == null || time.isBlank() ? "18:00" : time;
        endWorld = endWorld == null || endWorld.isBlank() ? "world_the_end" : endWorld;
        overworldWorld = overworldWorld == null || overworldWorld.isBlank() ? "world" : overworldWorld;
    }

    public static final EndCycleSettings DEFAULTS =
            new EndCycleSettings(true, "SATURDAY", 1, "18:00", 160, "world_the_end", "world");

    public CycleSchedule schedule() {
        return CycleSchedule.of(day, week, time);
    }

    public EndCycleSettings withEnabled(boolean value) {
        return new EndCycleSettings(value, day, week, time, radius, endWorld, overworldWorld);
    }
}
