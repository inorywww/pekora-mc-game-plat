package dev.gameplat.engine.control;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** 逻辑席号由对局分配。参赛身份、操作来源和可选的世界实体分别描述，不持有实体或连接。 */
public record SeatControl(UUID participant, Driver driver, Optional<UUID> entityId) {
    public enum Driver { PLAYER, COMPUTER }

    /** 只有代打真人时限制主动叫抢与加倍。女仆及接替女仆的电脑都按普通策略行动。 */
    public enum ComputerRole { REGULAR, DISCONNECTED_PLAYER }

    public SeatControl {
        Objects.requireNonNull(participant);
        Objects.requireNonNull(driver);
        Objects.requireNonNull(entityId);
    }

    public static SeatControl player(UUID player) {
        return new SeatControl(player, Driver.PLAYER, Optional.of(player));
    }

    public static SeatControl computer(UUID participant) {
        return new SeatControl(participant, Driver.COMPUTER, Optional.empty());
    }
}
