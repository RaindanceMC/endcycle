package de.raindancer.modules.endcycle;

import de.raindancer.modules.api.ModuleCommand;
import de.raindancer.modules.endcycle.command.EndCycleCommand;
import de.raindancer.modules.endcycle.util.PermissionNodes;

import java.util.List;

/**
 * Declared at bootstrap, filled in when the module starts: Paper registers commands before any plugin is
 * enabled, so the command asks for the services when it runs and the host answers for it until then.
 */
public final class EndCycleCommands {

    private static volatile EndCycleServices services;

    private EndCycleCommands() {
    }

    public static List<ModuleCommand> declared() {
        return List.of(ModuleCommand.of("endcycle", "When the End starts over next, and starting it by hand",
                        new EndCycleCommand(EndCycleCommands::require))
                .aliased("endreset")
                .taking("status: the month and when the End starts over next",
                        "reset confirm: start it over now")
                .needing(PermissionNodes.STATUS));
    }

    static void ready(EndCycleServices live) {
        services = live;
    }

    static void stopped() {
        services = null;
    }

    private static EndCycleServices require() {
        EndCycleServices live = services;
        if (live == null) {
            throw new IllegalStateException("the endcycle module is not running");
        }
        return live;
    }
}
