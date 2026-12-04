package de.raindancer.modules.endcycle.service;

import de.raindancer.core.ui.bossbar.BarPriority;
import de.raindancer.core.ui.bossbar.BarStyle;
import de.raindancer.core.ui.bossbar.BossBars;
import de.raindancer.core.ui.effect.Cues;
import de.raindancer.core.ui.effect.Effects;
import de.raindancer.core.ui.messages.Messages;
import de.raindancer.core.world.time.Countdown;
import de.raindancer.core.world.time.Times;
import de.raindancer.modules.endcycle.EndCycleSettings;
import de.raindancer.modules.endcycle.model.CycleSchedule;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.title.Title;
import org.bukkit.Server;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;

/** Everybody online, on the way to a reset and at it. Runs on the global thread. */
public final class CycleAnnouncer implements IEndCycleService {

    public static final String KEY = "reset";
    private static final String BAR = "endcycle:countdown";
    private static final Title.Times TICK = Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ofMillis(150));
    private static final Title.Times DONE = Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(4),
            Duration.ofSeconds(1));

    private final Server server;
    private final Messages messages;
    private final Effects effects;
    private final BossBars bars;
    private boolean barShown;

    public CycleAnnouncer(Server server, Messages messages, Effects effects, BossBars bars) {
        this.server = server;
        this.messages = messages;
        this.effects = effects;
        this.bars = bars;
    }

    @Override
    public void settings(EndCycleSettings value) {
        // Nothing here reads the settings; the countdown is handed its moment each second.
    }

    public void show(List<Countdown.Beat<String>> beats, Instant at) {
        boolean barred = false;
        for (Countdown.Beat<String> beat : beats) {
            switch (beat) {
                case Countdown.Reminder<String> reminder -> everybody(player -> {
                    messages.send(player, "endcycle.countdown-reminder", "remaining",
                            Times.describe(reminder.left()), "when", CycleSchedule.when(at));
                    effects.play(player.getUniqueId(), Cues.NOTIFY);
                });
                case Countdown.Bar<String> bar -> {
                    barred = true;
                    BarStyle style = BarStyle.of(messages.get("endcycle.countdown-bar", "clock",
                            Countdown.clock(bar.left()))).progress(bar.progress()).colour(BossBar.Color.PURPLE);
                    everybody(player -> bars.show(player.getUniqueId(), BAR, style, BarPriority.HIGH));
                }
                case Countdown.Tick<String> tick -> everybody(player -> {
                    player.showTitle(Title.title(messages.get("endcycle.countdown-title", "seconds", tick.seconds()),
                            messages.get("endcycle.countdown-subtitle"), TICK));
                    effects.play(player.getUniqueId(), Cues.COUNTDOWN);
                });
            }
        }
        if (!barred && barShown) {
            everybody(player -> bars.clear(player.getUniqueId(), BAR));
        }
        barShown = barred;
    }

    public void starting() {
        barShown = false;
        everybody(player -> {
            bars.clear(player.getUniqueId(), BAR);
            messages.send(player, "endcycle.starting");
            effects.play(player.getUniqueId(), Cues.COUNTDOWN_DONE);
        });
    }

    public void finished(boolean rebuilt, DragonReviver.Outcome outcome) {
        everybody(player -> {
            player.showTitle(Title.title(messages.get("endcycle.done-title"), messages.get("endcycle.done-subtitle"),
                    DONE));
            messages.send(player, rebuilt ? "endcycle.done" : "endcycle.done-without-island");
            if (outcome != DragonReviver.Outcome.NO_FIGHT) {
                messages.send(player, "endcycle.dragon-waits");
            }
        });
    }

    public void movedOut(Player player) {
        messages.send(player, "endcycle.moved-out");
    }

    private void everybody(Consumer<Player> action) {
        for (Player player : List.copyOf(server.getOnlinePlayers())) {
            action.accept(player);
        }
    }
}
