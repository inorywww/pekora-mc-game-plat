package dev.gameplat.common.client.colorcards.tabletop.lightning;

import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningStrike;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.ray;
import static dev.gameplat.common.client.colorcards.tabletop.lightning.StormFrame.smooth;

/** 云底、雷芯和席前映光都由同一放电脉冲驱动。不会生成世界光源或对镜头做闪白。 */
final class StrikeModel {
    private StrikeModel() {}

    static void draw(StormMesh mesh, StormFrame frame, LightningStrike strike, Vec3 target,
                     boolean decorate, Supplier<StormMesh> haloLayer) {
        if (strike.progress() >= 1) return;
        var pulse = StrikePulse.sample(strike.power(), strike.progress());
        boolean blocked = strike.outcome() == StrikeOutcome.SHIELD_BLOCKED;
        // 映光和外晕共用不写深度的缓冲，否则受击者眼前的透明面会挡住后绘制的天空。
        var glow = StrikeBolt.draw(mesh, frame, target, pulse, strike.progress(), decorate, blocked, haloLayer);
        if (pulse.impact() > 0) {
            double power = frame.style().level();
            // 满威力紧跟转盘 +8 时保留明亮雷芯，收敛周围反光，避免重复强化。
            double gain = blocked ? .35 : strike.showpiece() ? 1 : .76;
            double flash = gain * pulse.light();
            double after = .24 * smooth(0, .11, pulse.impact()) * (1 - smooth(.26, .98, pulse.impact()));
            double radius = blocked ? .12 : .23 + .19 * power;
            var spot = target.add(0, -.018, 0);
            light(glow, spot, new Vec3(radius, 0, 0), new Vec3(0, 0, radius), .85 * flash + gain * after);
            if (decorate && !blocked && flash > .01) {
                // 竖向的散射光只落在受击席牌背和角色身前，随主雷立即熄灭。
                var outward = ray(frame.angle());
                var across = ray(frame.angle() + Math.PI / 2);
                light(glow, target.add(0, .24, 0), across.scale(.55), new Vec3(0, .26, 0), .39 * flash);
                // 映光贴着座位，云底下沉蓄电时不能让光斑穿入桌布。
                var seat = new Vec3(frame.cloud().x, frame.foot().y + .60, frame.cloud().z)
                        .subtract(outward.scale(.42));
                light(glow, seat, across.scale(.60), new Vec3(0, .53, 0), .25 * flash);
            }
        }
    }

    private static void light(StormMesh mesh, Vec3 center, Vec3 u, Vec3 v, double strength) {
        if (strength < .005) return;
        var prev = center.add(u);
        for (int i = 1; i <= 16; i++) {
            double radians = Math.PI * i / 8;
            var end = center.add(u.scale(Math.cos(radians))).add(v.scale(Math.sin(radians)));
            mesh.gradient(center, center, prev, end, 0xFAFCFF, 0xC5D8ED, strength, 0);
            prev = end;
        }
    }
}
