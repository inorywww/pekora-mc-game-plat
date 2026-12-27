package dev.gameplat.common.client.effect;

import net.minecraft.world.phys.Vec3;

import java.util.function.IntToDoubleFunction;

/** 朝向镜头的折线带截面。相邻片段共享同一对边点，光芯和外晕可按同一截面独立绘制。 */
public record RibbonSection(Vec3 center, Vec3 offset) {
    /**
     * 按路径前后两点求切向。接近沿路径观察或相邻点重合时，沿用整条路径的横轴。
     * 每点半宽由调用方提供，坐标和相机方向须在同一空间。
     */
    public static RibbonSection[] facing(Vec3[] path, Vec3 view, Vec3 right, IntToDoubleFunction halfWidth) {
        if (path.length < 2) throw new IllegalArgumentException("A ribbon needs two or more points");
        int last = path.length - 1;
        var axis = path[last].subtract(path[0]).cross(view).normalize();
        if (axis.lengthSqr() < .01) axis = right;
        var sections = new RibbonSection[path.length];
        for (int i = 0; i <= last; i++) {
            double width = halfWidth.applyAsDouble(i);
            if (!Double.isFinite(width) || width < 0) throw new IllegalArgumentException("Invalid ribbon width");
            var direction = path[Math.min(last, i + 1)].subtract(path[Math.max(0, i - 1)]);
            var side = direction.cross(view).normalize();
            if (side.dot(axis) < 0) side = side.scale(-1);
            var offset = side.add(axis.scale(.48)).normalize().scale(width);
            sections[i] = new RibbonSection(path[i], offset);
        }
        return sections;
    }

    public Vec3 edge(double scale) {
        return center.add(offset.scale(scale));
    }

    /** 按中心和宽度一起截断当前段，前一段的端点不会随前锋移动。 */
    public RibbonSection lerp(RibbonSection next, double t) {
        return new RibbonSection(center.lerp(next.center, t), offset.lerp(next.offset, t));
    }
}
