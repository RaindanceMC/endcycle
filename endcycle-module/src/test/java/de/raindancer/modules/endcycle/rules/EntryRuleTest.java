package de.raindancer.modules.endcycle.rules;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EntryRuleTest {

    private final EntryRule rule = new EntryRule();

    @Test
    @DisplayName("only the End, only while it is rebuilt, and never for somebody allowed to stay")
    void refuses() {
        assertThat(rule.refuses(true, "world_the_end", "world_the_end", false)).isTrue();
        assertThat(rule.refuses(false, "world_the_end", "world_the_end", false)).isFalse();
        assertThat(rule.refuses(true, "world_nether", "world_the_end", false)).isFalse();
        assertThat(rule.refuses(true, "world_the_end", "world_the_end", true)).isFalse();
    }

    @Test
    @DisplayName("somebody on the island is moved out; somebody on an outer island is left alone")
    void movesOut() {
        assertThat(rule.mustLeave(true, 40, 40, 160, false)).isTrue();
        assertThat(rule.mustLeave(true, 180, 0, 160, false)).as("a margin around the island").isTrue();
        assertThat(rule.mustLeave(true, 1000, 0, 160, false)).isFalse();
        assertThat(rule.mustLeave(false, 0, 0, 160, false)).isFalse();
        assertThat(rule.mustLeave(true, 0, 0, 160, true)).isFalse();
    }
}
