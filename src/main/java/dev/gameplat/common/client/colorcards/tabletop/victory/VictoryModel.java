package dev.gameplat.common.client.colorcards.tabletop.victory;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.gameplat.common.client.colorcards.tabletop.layout.PileProfile;
import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.animation.VictoryTiming.LAND;
import static dev.gameplat.common.client.colorcards.tabletop.victory.PaperMesh.*;

/** 胜利仅跟随公开终局帧。赢家离座后仍以原来的实椅定位。 */
public final class VictoryModel {
    private VictoryModel() {}

    public static void draw(TabletopLayout layout, int chair, int discardSize, float progress,
                            boolean decorate, boolean localWinner, PoseStack.Pose pose, VertexConsumer out, int overlay) {
        if (progress >= 1 || !ColorCards.CHAIRS.contains(chair)) return;
        var mesh = new PaperMesh(pose, out, overlay);
        var seat = layout.hand(chair);
        var center = layout.discard().anchor().base();
        var top = center.add(0, PileProfile.of(discardSize).height() + .013, 0);
        if (progress < .22) wave(mesh, top, progress / .22);
        PaperCrown.draw(mesh, top, seat, progress);
        PaperFireworks.draw(mesh, seat, progress, decorate);
        if (localWinner) glow(mesh, seat, progress);
    }

    private static void wave(PaperMesh mesh, Vec3 top, double t) {
        double fade = 1 - smooth(.35, 1, t);
        double reach = .19 + 1.05 * t * (2 - t);
        double width = .119 - .085 * t;
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16;
            double b = (i + 1) * Math.PI / 16;
            // 每个色区的边缘带一道短促的亮线，前沿高于内沿，以便低视角辨认。
            int rgb = color(i / 8);
            double r = reach + (i % 2) * .027;
            var l = circle(top, a, r, .043 * fade);
            var h = circle(top, b, r, .043 * fade);
            mesh.face(circle(top, a, r - width, 0), circle(top, b, r - width, 0),
                    h, l, rgb, .88 * fade);
            mesh.face(l, h, circle(top, b, r + .018, .044 * fade),
                    circle(top, a, r + .018, .044 * fade), CREAM, fade);
        }
    }

    private static Vec3 circle(Vec3 origin, double angle, double radius, double up) {
        return origin.add(Math.cos(angle) * radius, up, Math.sin(angle) * radius);
    }

    private static void glow(PaperMesh mesh, TabletopLayout.Anchor seat, double t) {
        if (t < LAND - .09) return;
        double grow = smooth(LAND - .09, LAND + .08, t);
        double fade = grow * (1 - smooth(.78, 1, t));
        if (seat.diagonal()) {
            // 角位桌沿向内收，中央铜钉两侧各展开一段短光带。
            double end = .13 + .20 * grow;
            band(mesh, seat, -.25, -end, -.13, fade);
            band(mesh, seat, -.25, .13, end, fade);
        } else {
            band(mesh, seat, -.43, -.84 * grow, .84 * grow, fade);
        }
    }

    private static void band(PaperMesh mesh, TabletopLayout.Anchor seat, double edge, double left, double right, double fade) {
        for (int i = 0; i < 3; i++) {
            double z = edge + .039 * i;
            mesh.face(seat.offset(left, z, .012), seat.offset(right, z, .012),
                    seat.offset(right, z + .039, .012), seat.offset(left, z + .039, .012),
                    i == 1 ? CREAM : GOLD, i == 1 ? fade : fade * .56);
        }
    }
}
