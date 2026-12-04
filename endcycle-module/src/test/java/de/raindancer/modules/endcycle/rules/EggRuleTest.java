package de.raindancer.modules.endcycle.rules;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EggRuleTest {

    private final EggRule rule = new EggRule();

    @Test
    @DisplayName("before the first reset nothing is old: eggs from before the module stay until then")
    void cycleZeroKeepsEverything() {
        assertThat(rule.itemIsOld(null, 0)).isFalse();
        assertThat(rule.blockIsOld("world_the_end;5;60;5", Set.of(), false, 0)).isFalse();
        assertThat(rule.chunkNeedsSweep(null, 0)).isFalse();
    }

    @Test
    @DisplayName("an egg item is this month's only if it carries this month's stamp")
    void itemStamps() {
        assertThat(rule.itemIsOld(3, 3)).isFalse();
        assertThat(rule.itemIsOld(2, 3)).isTrue();
        assertThat(rule.itemIsOld(null, 3)).isTrue();
    }

    @Test
    @DisplayName("a placed egg is this month's if it was seen arriving or sits on the exit portal")
    void blocks() {
        Set<String> known = Set.of("world_the_end;5;60;5");
        assertThat(rule.blockIsOld("world_the_end;5;60;5", known, false, 1)).isFalse();
        assertThat(rule.blockIsOld("world;1;2;3", known, false, 1)).isTrue();
        assertThat(rule.blockIsOld("world_the_end;0;65;0", known, true, 1)).isFalse();
    }

    @Test
    @DisplayName("a chunk is swept once per month, and never before the first reset")
    void chunkSweeps() {
        assertThat(rule.chunkNeedsSweep(null, 2)).isTrue();
        assertThat(rule.chunkNeedsSweep(1, 2)).isTrue();
        assertThat(rule.chunkNeedsSweep(2, 2)).isFalse();
    }

    @Test
    @DisplayName("an unstamped egg item appearing in the world is this month's, a stamped one keeps its stamp")
    void stampOnSpawn() {
        assertThat(rule.stampFor(null, 4)).contains(4);
        assertThat(rule.stampFor(3, 4)).isEmpty();
    }

    @Test
    @DisplayName("the dragon lays one egg per month, the first time it dies after the reset")
    void oneEggPerMonth() {
        assertThat(rule.eggMayForm(false)).isTrue();
        assertThat(rule.eggMayForm(true)).isFalse();
    }
}
