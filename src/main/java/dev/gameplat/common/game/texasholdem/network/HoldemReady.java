package dev.gameplat.common.game.texasholdem.network;

/** 仅发送在座真人准备人数和接收者本人状态，不公开各席选择。 */
public record HoldemReady(int count, int total, boolean self) {
    public static final HoldemReady NONE = new HoldemReady(0, 0, false);

    public HoldemReady {
        if (count < 0 || count > total || total > 8 || self && count == 0) {
            throw new IllegalArgumentException("Invalid readiness");
        }
    }
}
