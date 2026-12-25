package dev.gameplat.common.game.doudizhu.network;

import java.util.Optional;

public record DoudizhuUpdate(Optional<DoudizhuView> view, boolean open) {}
