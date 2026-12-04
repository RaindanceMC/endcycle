package de.raindancer.modules.endcycle.util;

import org.bukkit.Server;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;

import java.util.List;

/**
 * What this module asks about somebody, registered in code because a hosted module has no descriptor. An
 * unregistered node would mean "operators only" and refuse {@code /endcycle} to every player.
 */
public final class PermissionNodes {

    /** {@code /endcycle}: when the End starts over next. */
    public static final String STATUS = "rainsendcycle.status";

    /** Starting a reset by hand. */
    public static final String ADMIN = "rainsendcycle.admin";

    /** Not turned away from the End while it is rebuilt, and not moved out of it. */
    public static final String BYPASS = "rainsendcycle.bypass";

    private PermissionNodes() {
    }

    public static List<Permission> declared() {
        return List.of(
                new Permission(STATUS, "See when the End starts over next", PermissionDefault.TRUE),
                new Permission(ADMIN, "Start the End over by hand", PermissionDefault.OP),
                new Permission(BYPASS, "Stay in the End while it is rebuilt", PermissionDefault.FALSE));
    }

    /** @return how many were added */
    public static int register(Server server) {
        if (server == null) {
            return 0;
        }
        int added = 0;
        for (Permission permission : declared()) {
            if (server.getPluginManager().getPermission(permission.getName()) != null) {
                continue;
            }
            try {
                server.getPluginManager().addPermission(permission);
                added++;
            } catch (IllegalArgumentException alreadyThere) {
                // Registered by another copy between the check and the add.
            }
        }
        return added;
    }
}
