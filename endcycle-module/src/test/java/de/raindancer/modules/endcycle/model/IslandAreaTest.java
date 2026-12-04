package de.raindancer.modules.endcycle.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IslandAreaTest {

    private final IslandArea area = new IslandArea(160);

    @Test
    @DisplayName("a circle around 0,0: inside, on the edge, outside")
    void circle() {
        assertThat(area.covers(0, 0)).isTrue();
        assertThat(area.covers(160, 0)).isTrue();
        assertThat(area.covers(113, 113)).isTrue();
        assertThat(area.covers(114, 114)).isFalse();
        assertThat(area.covers(-161, 0)).isFalse();
    }

    @Test
    @DisplayName("every chunk the circle touches, and none it does not")
    void chunks() {
        assertThat(area.chunks()).contains(new IslandArea.ChunkKey(0, 0), new IslandArea.ChunkKey(-10, 0),
                new IslandArea.ChunkKey(10, 0));
        assertThat(area.chunks()).doesNotContain(new IslandArea.ChunkKey(10, 10), new IslandArea.ChunkKey(11, 0),
                new IslandArea.ChunkKey(-11, 0));
        assertThat(area.chunks()).allMatch(chunk -> area.touches(chunk));
        assertThat(area.chunks()).hasSizeBetween(300, 360);
    }

    @Test
    @DisplayName("the twenty end gateway spots sit where the game puts them, each with its frame kept")
    void gateways() {
        assertThat(IslandArea.GATEWAYS).hasSize(20).contains(new IslandArea.Spot(96, 75, 0),
                new IslandArea.Spot(-96, 75, -1));
        assertThat(IslandArea.GATEWAYS).allMatch(spot -> spot.y() == 75);
        assertThat(area.keeps(96, 75, 0)).isTrue();
        assertThat(area.keeps(97, 77, 1)).isTrue();
        assertThat(area.keeps(97, 78, 1)).isFalse();
        assertThat(area.keeps(98, 75, 0)).isFalse();
        assertThat(area.keeps(0, 64, 0)).isFalse();
    }

    @Test
    @DisplayName("too small a radius would cut the island, too large one reaches the outer islands")
    void clamped() {
        assertThat(new IslandArea(20).radius()).isEqualTo(IslandArea.SMALLEST);
        assertThat(new IslandArea(5000).radius()).isEqualTo(IslandArea.LARGEST);
    }
}
