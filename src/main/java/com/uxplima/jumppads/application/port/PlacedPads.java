package com.uxplima.jumppads.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.jumppads.domain.BlockSpot;
import com.uxplima.jumppads.domain.PlacedPad;

public interface PlacedPads {

    Optional<PlacedPad> at(BlockSpot spot);

    void put(PlacedPad pad);

    boolean remove(BlockSpot spot);

    List<PlacedPad> all();
}
