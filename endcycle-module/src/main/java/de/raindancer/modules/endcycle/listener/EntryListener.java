package de.raindancer.modules.endcycle.listener;

import de.raindancer.core.ui.messages.Messages;
import de.raindancer.modules.endcycle.EndCycleSettings;
import de.raindancer.modules.endcycle.rules.EntryRule;
import de.raindancer.modules.endcycle.service.EndCycleService;
import de.raindancer.modules.endcycle.util.PermissionNodes;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerPortalEvent;

import java.util.function.Supplier;

/**
 * Nobody walks into the End through a portal while its island is rebuilt. Teleports by command meet the same
 * door through Core's world entry rules, registered by the module.
 */
public final class EntryListener implements IEndCycleListener {

    private final EndCycleService service;
    private final EntryRule rule;
    private final Supplier<EndCycleSettings> settings;
    private final Messages messages;

    public EntryListener(EndCycleService service, EntryRule rule, Supplier<EndCycleSettings> settings,
                         Messages messages) {
        this.service = service;
        this.rule = rule;
        this.settings = settings;
        this.messages = messages;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        Player player = event.getPlayer();
        if (event.getTo() == null || event.getTo().getWorld() == null) {
            return;
        }
        if (rule.refuses(service.resetting(), event.getTo().getWorld().getName(), settings.get().endWorld(),
                player.hasPermission(PermissionNodes.BYPASS))) {
            event.setCancelled(true);
            messages.send(player, "endcycle.entry-refused");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent event) {
        if (event.getTo() == null || event.getTo().getWorld() == null) {
            return;
        }
        if (rule.refuses(service.resetting(), event.getTo().getWorld().getName(), settings.get().endWorld(), false)) {
            event.setCancelled(true);
        }
    }
}
