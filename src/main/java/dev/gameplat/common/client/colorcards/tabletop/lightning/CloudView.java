package dev.gameplat.common.client.colorcards.tabletop.lightning;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** 眼位与云底都采用桌心方块局部坐标。仅补偿云体，落雷起终点和云影始终在原位。 */
public record CloudView(Vec3 eye, float projection) {
    static final CloudView UNSCALED = new CloudView(Vec3.ZERO, 0);

    public static CloudView at(Vec3 camera, BlockPos table, float projection) {
        return new CloudView(camera.subtract(table.getX(), table.getY(), table.getZ()), projection);
    }

    double scale(Vec3 cloud) {
        if (!(projection > 0) || !Float.isFinite(projection)) return 1;
        // 投影矩阵 m11 为 cot(垂直 FOV / 2)。只补一部分视角差，保留近大远小。
        double distance = eye.distanceTo(cloud) / projection;
        return .82 + .32 * StormFrame.smooth(2.4, 6.2, distance);
    }
}
