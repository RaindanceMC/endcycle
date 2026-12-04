package de.raindancer.modules.endcycle.rules;

/** Who may be in the End while its island is rebuilt. */
public final class EntryRule implements IEndCycleRule {

    /** How far beyond the rebuilt circle somebody is still moved out, so nobody stands at its edge. */
    public static final int MARGIN = 32;

    public boolean refuses(boolean resetting, String target, String endWorld, boolean bypass) {
        return resetting && !bypass && target.equals(endWorld);
    }

    public boolean mustLeave(boolean resetting, double x, double z, int radius, boolean bypass) {
        double reach = radius + MARGIN;
        return resetting && !bypass && x * x + z * z <= reach * reach;
    }
}
