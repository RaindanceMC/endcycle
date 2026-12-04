package de.raindancer.modules.endcycle;

import de.raindancer.core.data.settings.SettingsStore;
import de.raindancer.core.platform.log.LogChannel;
import de.raindancer.core.platform.util.Scheduling;
import de.raindancer.core.ui.messages.Messages;
import de.raindancer.core.world.time.Countdown;
import de.raindancer.modules.api.FlexModule;
import de.raindancer.modules.api.ModuleCommand;
import de.raindancer.modules.api.ModuleContext;
import de.raindancer.modules.api.ModuleInfo;
import de.raindancer.modules.endcycle.listener.EggListener;
import de.raindancer.modules.endcycle.listener.EntryListener;
import de.raindancer.modules.endcycle.listener.SweepListener;
import de.raindancer.modules.endcycle.model.CycleSchedule;
import de.raindancer.modules.endcycle.rules.EggRule;
import de.raindancer.modules.endcycle.rules.EntryRule;
import de.raindancer.modules.endcycle.service.CycleAnnouncer;
import de.raindancer.modules.endcycle.service.CycleRunner;
import de.raindancer.modules.endcycle.service.DragonReviver;
import de.raindancer.modules.endcycle.service.EggSweeper;
import de.raindancer.modules.endcycle.service.EndCycleService;
import de.raindancer.modules.endcycle.service.IslandRebuilder;
import de.raindancer.modules.endcycle.store.CycleStore;
import de.raindancer.modules.endcycle.util.PermissionNodes;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Server;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Once a month the End starts over: its main island rebuilt from the seed, every egg from the month before gone
 * wherever it is, and the dragon back for a new fight that lays a new egg.
 */
public final class EndCycleModule implements FlexModule {

    private static final ModuleInfo INFO = ModuleInfo.of("endcycle", "End Cycle", "0.1.0")
            .describedAs("Once a month the End's island is rebuilt, the dragon egg goes back to nobody and the "
                    + "dragon returns")
            .by("Raindancer118");

    /** Online players are checked for old eggs this often, in seconds: eggs coming out of other plugins' storage. */
    private static final int PLAYER_SWEEP_SECONDS = 5;

    @Override
    public ModuleInfo info() {
        return INFO;
    }

    @Override
    public void enable(ModuleContext context) {
        LogChannel log = context.log();
        Server server = context.plugin().getServer();
        SettingsStore<EndCycleSettings> settings = context.settings(EndCycleSettings.class, EndCycleSettings.DEFAULTS);
        Messages messages = context.core().messages();
        messages.defineFrom(EndCycleModule.class.getResourceAsStream("messages.yml"),
                context.chat().brand()::chatPrefix);
        int registered = PermissionNodes.register(server);
        if (registered > 0) {
            log.info("{} permission(s) registered.", registered);
        }

        EggRule eggs = new EggRule();
        EntryRule entry = new EntryRule();
        EndCycleService cycle = new EndCycleService(new CycleStore(context.dataFolder()), eggs, log, settings.current());
        cycle.load(Instant.now());
        cycle.writeWith(write -> Scheduling.async(context.plugin(), write));
        EggSweeper sweeper = new EggSweeper(cycle, eggs, log, settings.current());
        IslandRebuilder rebuilder = new IslandRebuilder(context.plugin(), context.core().worldRegenerator(), log,
                settings.current());
        DragonReviver reviver = new DragonReviver(log, settings.current());
        CycleAnnouncer announcer = new CycleAnnouncer(server, messages, context.core().effects(),
                context.core().bossBars());
        CycleRunner runner = new CycleRunner(context.plugin(), cycle, sweeper, rebuilder, reviver, announcer, entry,
                log, settings.current());
        settings.onChange(value -> {
            cycle.settings(value);
            sweeper.settings(value);
            rebuilder.settings(value);
            reviver.settings(value);
            runner.settings(value);
        });

        context.listener(new EggListener(cycle, eggs, sweeper));
        context.listener(new SweepListener(cycle, eggs, sweeper));
        context.listener(new EntryListener(cycle, entry, settings::current, messages));
        context.closeWith(context.core().worldEntryRules().register("endcycle", (player, target) ->
                entry.refuses(cycle.resetting(), target.getName(), settings.current().endWorld(),
                        player.hasPermission(PermissionNodes.BYPASS))
                        ? Optional.of(messages.prefixed("endcycle.entry-refused"))
                        : Optional.empty()));

        Countdown<String> countdown = new Countdown<>();
        int[] seconds = {0};
        ScheduledTask clock = Scheduling.globalTimer(context.plugin(), 20L, 20L, task -> {
            Instant now = Instant.now();
            Instant next = cycle.nextReset();
            Map<String, Instant> moments = cycle.enabled() && !cycle.resetting()
                    ? Map.of(CycleAnnouncer.KEY, next) : Map.of();
            announcer.show(countdown.step(moments, now), next);
            if (cycle.due(now) && !runner.running()) {
                runner.start();
            }
            if (cycle.resetting()) {
                runner.moveOut(server.getWorld(settings.current().endWorld()));
            }
            if (++seconds[0] % PLAYER_SWEEP_SECONDS == 0 && cycle.cycle() > 0) {
                for (Player player : List.copyOf(server.getOnlinePlayers())) {
                    Scheduling.entity(context.plugin(), player, () -> sweeper.sweep(player));
                }
            }
        });
        context.closeWith(clock::cancel);

        if (cycle.resetting()) {
            // A restart in the middle of a reset: finish it once the worlds are there.
            Scheduling.globalLater(context.plugin(), 100L, runner::start);
        }

        EndCycleCommands.ready(new EndCycleServices(messages, settings::current, cycle, runner));
        log.info("End Cycle is up: month {}, the End starts over {}.", cycle.cycle(),
                cycle.enabled() ? CycleSchedule.when(cycle.nextReset()) : "only by command");
    }

    @Override
    public List<ModuleCommand> commands() {
        return EndCycleCommands.declared();
    }

    @Override
    public void disable() {
        EndCycleCommands.stopped();
    }
}
