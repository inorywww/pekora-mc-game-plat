package dev.gameplat.common.client.colorcards.tabletop.wheel;

import dev.gameplat.common.world.seat.SeatEntity;

import java.util.UUID;

/** 世界坐标下的展开位置和每个盘面像素的格数。屏幕比例按透视投影的竖轴计算。 */
record WheelPlacement(float centerY, float unit) {
    static final int RADIUS = 48;
    private static final double DIAMETER = .36;
    private static final double CENTER = .27;

    // 旁观者使用固定世界大小，约等于默认 70° 视野入座时的盘面。走远时会自然变小。
    static final WheelPlacement SPECTATOR = new WheelPlacement(1.70f, .48f / RADIUS);

    /** 一次转盘只在浮出时采样一次入座视线。转头不改变悬浮点，切换 FOV 仍可重算。 */
    static final class Anchor {
        private UUID round;
        private long turn;
        private double distance, eye, pitch;

        WheelPlacement seated(UUID roundId, long turnId, double horizontal, double eyeHeight, float lookDown,
                              float projectionY, double floor) {
            if (turnId != turn || !roundId.equals(round)) {
                round = roundId;
                turn = turnId;
                distance = horizontal;
                eye = eyeHeight;
                // 环顾时可能恰巧起转，只在看向牌桌的俯角范围取样，其他角度采用初始坐姿。
                pitch = Math.toRadians(lookDown >= SeatEntity.TABLE_PITCH && lookDown <= 18.5f
                        ? lookDown : SeatEntity.TABLE_PITCH);
            }
            if (!Float.isFinite(projectionY) || projectionY <= 0 || distance <= 0) return SPECTATOR;

            // 投影矩阵的 m11 为 cot(垂直 FOV / 2)。固定桌心 X/Z，沿世界竖轴解出圆心，
            // 再用该点的相机深度换算半径。正上方指针比盘沿多 7 单位，距顶约 6%。
            double slope = (1 - 2 * CENTER) / projectionY;
            double cos = Math.cos(pitch), sin = Math.sin(pitch);
            double depth = distance / (cos + slope * sin);
            double height = eye + depth * (slope * cos - sin);
            // 极端变焦和非标准眼高时优先避开牌堆，并留在四色牌的 3.75 格渲染范围内。
            height = Math.max(floor + .05, Math.min(2.55, height));
            double radius = Math.min(DIAMETER * depth / projectionY, Math.min(1, height - floor));
            return new WheelPlacement((float) height, (float) (radius / RADIUS));
        }
    }
}
