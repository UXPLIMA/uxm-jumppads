package com.uxplima.jumppads.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class BlockSpotTest {

    @Test
    void aSpotReadsBackWhatItWrote() {
        BlockSpot spot = new BlockSpot("world", -12, 64, 300);

        assertThat(BlockSpot.parse(spot.written())).isEqualTo(spot);
    }

    @Test
    void aSpotThatIsNotFourPartsIsRefused() {
        assertThatThrownBy(() -> BlockSpot.parse("world 1 2")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BlockSpot.parse("world a 2 3")).isInstanceOf(IllegalArgumentException.class);
    }
}
