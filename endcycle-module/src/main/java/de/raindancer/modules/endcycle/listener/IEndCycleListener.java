package de.raindancer.modules.endcycle.listener;

import org.bukkit.event.Listener;

import java.util.UUID;

/** A listener that remembers somebody lets go of them when they leave. */
public interface IEndCycleListener extends Listener {

    default void forget(UUID player) {
    }
}
