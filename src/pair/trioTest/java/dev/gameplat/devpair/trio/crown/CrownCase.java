package dev.gameplat.devpair.trio.crown;

import dev.gameplat.devpair.trio.flight.FlightCase;

import java.util.List;

/** 固定实际牌序，不直接创建结算或动画。A 在西侧，B 在北侧。 */
public enum CrownCase {
    DUET, REFILL, RUN, CLEAR, DEFENSE, WHEEL;

    public boolean twoAnnouncements() {
        return this == DUET || this == REFILL;
    }

    public int winnerChair() {
        return this == REFILL ? 0 : 3;
    }

    public int remaining() {
        return this == DUET ? 1 : this == REFILL ? 3 : 5;
    }

    public List<String> hand() {
        return switch (this) {
            // 与规则中的双人收尾一致。红蓝同点 → 蓝 6 → 蓝 8。
            case DUET -> List.of("red/5/1", "blue/5/1", "blue/8/1");
            case REFILL -> List.of("red/1/1", "red/5/1");
            case RUN -> FlightCase.REVERSE5.order();
            case CLEAR -> List.of("red/clear_color/1", "red/1/1", "red/3/1", "red/5/1", "red/7/1");
            case DEFENSE -> List.of("red/reverse/1");
            case WHEEL -> List.of("none/wheel/1");
        };
    }

    public List<String> opponent() {
        return switch (this) {
            case DUET -> List.of("blue/6/1", "red/9/2");
            case REFILL -> List.of("red/draw_two/1", "red/8/1");
            default -> List.of("blue/1/1", "green/3/1", "red/2/1", "green/4/1", "yellow/9/1");
        };
    }
}
