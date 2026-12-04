package de.raindancer.modules.endcycle.service;

import de.raindancer.modules.endcycle.EndCycleSettings;

/** A service acts and asks rules; it is told when the settings change. */
public interface IEndCycleService {

    void settings(EndCycleSettings settings);
}
