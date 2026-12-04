package de.raindancer.modules.endcycle.command;

import de.raindancer.core.platform.command.MistypedCommand;
import de.raindancer.core.world.time.Times;
import de.raindancer.modules.endcycle.EndCycleServices;
import de.raindancer.modules.endcycle.model.CycleSchedule;
import de.raindancer.modules.endcycle.util.PermissionNodes;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** {@code /endcycle}: when the End starts over next; for staff, starting it now. */
public final class EndCycleCommand implements IEndCycleCommand {

    private final Supplier<EndCycleServices> services;

    public EndCycleCommand(Supplier<EndCycleServices> services) {
        this.services = services;
    }

    @Override
    public void execute(@NotNull CommandSourceStack source, String @NotNull [] args) {
        EndCycleServices live = services.get();
        CommandSender sender = source.getSender();
        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            status(live, sender);
            return;
        }
        if (args[0].equalsIgnoreCase("reset")) {
            reset(live, sender, args);
            return;
        }
        if (!MistypedCommand.subcommand(sender, "endcycle", args, 0, suggest(source, new String[]{""}))) {
            live.messages().send(sender, "endcycle.usage");
        }
    }

    private void status(EndCycleServices live, CommandSender sender) {
        if (live.cycle().resetting()) {
            live.messages().send(sender, "endcycle.status-running", "month", live.cycle().cycle());
            return;
        }
        if (!live.cycle().enabled()) {
            live.messages().send(sender, "endcycle.status-off", "month", live.cycle().cycle());
            return;
        }
        Instant next = live.cycle().nextReset();
        live.messages().send(sender, "endcycle.status", "month", live.cycle().cycle(),
                "when", CycleSchedule.when(next), "remaining", Times.describe(Duration.between(Instant.now(), next)));
        live.messages().send(sender, live.cycle().eggMayForm() ? "endcycle.status-egg-waiting"
                : "endcycle.status-egg-taken");
    }

    private void reset(EndCycleServices live, CommandSender sender, String[] args) {
        if (!sender.hasPermission(PermissionNodes.ADMIN)) {
            live.messages().send(sender, "endcycle.no-permission");
            return;
        }
        if (args.length < 2 || !args[1].equalsIgnoreCase("confirm")) {
            live.messages().send(sender, "endcycle.reset-confirm");
            return;
        }
        live.messages().send(sender, live.runner().start() ? "endcycle.reset-started" : "endcycle.reset-running");
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack source, String @NotNull [] args) {
        boolean admin = source.getSender().hasPermission(PermissionNodes.ADMIN);
        if (args.length <= 1) {
            String typed = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            return (admin ? List.of("status", "reset") : List.of("status")).stream()
                    .filter(option -> option.startsWith(typed)).toList();
        }
        if (args.length == 2 && admin && args[0].equalsIgnoreCase("reset")) {
            return "confirm".startsWith(args[1].toLowerCase(Locale.ROOT)) ? List.of("confirm") : List.of();
        }
        return List.of();
    }
}
