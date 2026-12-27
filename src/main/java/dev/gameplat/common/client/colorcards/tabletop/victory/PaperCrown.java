package dev.gameplat.common.client.colorcards.tabletop.victory;

import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout.Anchor;
import net.minecraft.world.phys.Vec3;

import static dev.gameplat.common.client.colorcards.tabletop.animation.VictoryTiming.LAND;
import static dev.gameplat.common.client.colorcards.tabletop.victory.PaperMesh.*;

/** 四条纸带各折出一高一低两枚冠尖，所有折面始终由同一组纸边连接。 */
final class PaperCrown {
    private static final double REST = .254;
    private static final double RISE = .456;

    private PaperCrown() {}

    static double height(double t) {
        if (t < LAND) {
            double fall = Math.max(0, (t - .405) / (LAND - .405));
            return RISE - (RISE - REST) * fall * fall;
        }
        double bounce = Math.min(1, (t - LAND) / .16);
        return REST + .057 * 4 * bounce * (1 - bounce);
    }

    static void draw(PaperMesh mesh, Vec3 top, Anchor seat, double t) {
        double fold = smooth(.23, .41, t);
        double alpha = 1 - smooth(.84, 1, t);
        for (int strip = 0; strip < 4; strip++) {
            Edge left = edge(top, seat, strip, 0, t, fold);
            for (int i = 1; i <= 4; i++) {
                if (left.base.equals(top)) break;
                Edge right = edge(top, seat, strip, i, t, fold);
                int tone = (i % 2 == 0) ? shade(strip) : color(strip);
                mesh.face(left.base, right.base, right.tip, left.tip, tone, alpha);
                // 折到位后，压出三道深浅相间的烫金底边和冠尖上的金线。
                if (fold > 0) {
                    band(mesh, left, right, 0, .017, 0x9B4022, alpha * fold);
                    band(mesh, left, right, .017, .060, GOLD, alpha * fold);
                    band(mesh, left, right, .060, .072, CREAM, alpha * fold);
                    mesh.face(left.line(.016), right.line(.016), right.line(0), left.line(0), CREAM, alpha * fold);
                    if (i == 1) diamond(mesh, right, smooth(.65, 1, fold) * alpha);
                }
                left = right;
            }
        }
    }

    private static Edge edge(Vec3 top, Anchor seat, int strip, int i, double t, double fold) {
        // 同一条带的尾端晚一步离开牌顶，接缝两侧最终共用相同角度。
        double progress = smooth(.012 + i * .038, .232 + i * .039, t);
        double arc = 4 * progress * (1 - progress);
        double turn = (4 * strip + i - 1) * Math.PI / 8;
        double reach = .114 + fold * (i == 1 ? .19 : i == 3 ? .123 : .007);
        double flare = .012 + fold * (i % 2 == 1 ? .065 : .006);
        double x = Math.sin(turn);
        double z = Math.cos(turn);
        var radial = seat.offset(x, -z, 0).subtract(seat.base());
        var target = seat.offset(.211 * x, .28 - .211 * z, height(t));
        // 四条独立的弧线从桌心绕向实椅前方，绕开相邻的手牌堆。
        double side = switch (strip) {
            case 0 -> -.29;
            case 1 -> .32;
            case 2 -> -.48;
            default -> .46;
        };
        var bend = seat.offset(side, .095 * (strip - 1.5), .25 + .05 * (strip % 2)).subtract(seat.base());
        var base = top.lerp(target, progress).add(bend.scale(arc));
        var tip = base.add(radial.scale(flare * progress)).add(0, reach * Math.min(1, progress * 6), 0);
        return new Edge(base, tip, radial);
    }

    private record Edge(Vec3 base, Vec3 tip, Vec3 radial) {
        Vec3 rim(double up) {
            return base.add(radial.scale(.006 + up * .28)).add(0, up, 0);
        }

        Vec3 line(double down) {
            return tip.add(radial.scale(.003)).add(0, -down, 0);
        }
    }

    private static void band(PaperMesh mesh, Edge left, Edge right, double bottom, double top,
                             int rgb, double alpha) {
        mesh.face(left.rim(bottom), right.rim(bottom), right.rim(top), left.rim(top), rgb, alpha);
    }

    private static void diamond(PaperMesh mesh, Edge peak, double alpha) {
        var center = peak.base.add(peak.radial.scale(.065)).add(0, .145, 0);
        var side = new Vec3(peak.radial.z, 0, -peak.radial.x).scale(.030);
        mesh.face(center.add(side), center.add(0, .044, 0), center.subtract(side),
                center.add(0, -.044, 0), CREAM, alpha);
    }
}
