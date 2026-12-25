package dev.gameplat.common.client.input;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** 只计算视角，各游戏在当前桌面选择自己的世界坐标目标。 */
public record TableAim(float yaw, float pitch) {
    public Optional<TableAim> towards(Vec3 eye, Vec3 target) {
        Vec3 delta = target.subtract(eye);
        if (delta.lengthSqr() < 1e-10) return Optional.empty();
        double horizontal = delta.horizontalDistance();
        // MC 正南为 0，向下俯视为正。正上、正下保留当前水平朝向。
        float desired = horizontal < 1e-6 ? yaw : (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float down = (float) Math.toDegrees(Math.atan2(-delta.y, horizontal));
        return Optional.of(new TableAim(yaw + Mth.wrapDegrees(desired - yaw), Mth.clamp(down, -90, 90)));
    }
}
