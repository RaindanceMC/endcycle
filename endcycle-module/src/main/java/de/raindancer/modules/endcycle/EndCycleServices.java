package de.raindancer.modules.endcycle;

import de.raindancer.core.ui.messages.Messages;
import de.raindancer.modules.endcycle.service.CycleRunner;
import de.raindancer.modules.endcycle.service.EndCycleService;

import java.util.function.Supplier;

/** What the command needs, built once by the module. */
public record EndCycleServices(Messages messages, Supplier<EndCycleSettings> settings, EndCycleService cycle,
                               CycleRunner runner) {
}
