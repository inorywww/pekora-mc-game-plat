package dev.gameplat.common.client.colorcards.tabletop.lightning;

import dev.gameplat.common.client.colorcards.tabletop.layout.TabletopLayout;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningCheck;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningState;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningStrike;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.StrikeOutcome;
import dev.gameplat.common.client.colorcards.tabletop.style.LightningStyle;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** 由事件进度而非本地倒计时驱动。云底和席前阴影始终共用同一条径向轴。 */
record StormFrame(LightningStyle style, Vec3 cloud, Vec3 foot, double angle,
                  double summon, double charge, double release, double disperse, double wave, double flash,
                  double trail) {
    // 桌布平面起算。升档只增大云团，不移动传云与雷芯共用的基准点。
    private static final double CLOUD_BASE = 3.01;

    static StormFrame sample(TabletopLayout layout, @Nullable LightningState state,
                             @Nullable LightningCheck check, @Nullable LightningStrike strike,
                             boolean paused, long millis) {
        var center = layout.discard().anchor().base();
        int from, to;
        double sweep = 0, distance = 0, charge, summon = 1, release = 0, disperse = 0, trail = 0;
        LightningStyle style;
        if (strike != null) {
            style = LightningStyle.of(strike.power());
            from = to = strike.chair();
            charge = 1 - smooth(.15, .60, strike.progress());
            disperse = smooth(.45, 1, strike.progress());
        } else {
            if (state == null) throw new IllegalArgumentException("Missing lightning state");
            style = state.style();
            from = to = state.chair();
            charge = state.hit() ? 1 : 0;
            if (state.phase() == LightningPhase.PASSING && state.targetChair() >= 0) {
                to = state.targetChair();
                if (state.summoned()) {
                    summon = state.progress();
                    from = to;
                } else {
                    sweep = TabletopLayout.sweep(from, to, state.clockwise());
                    double t = state.progress();
                    distance = smooth(0, 1, t);
                    // 云尾稍慢于云心，起止位置与持有态相接。
                    trail = sweep * (distance - smooth(0, 1, t - .16)) * (1 - smooth(.8, 1, t));
                }
            } else if (check != null) {
                double t = check.progress();
                charge = smooth(0, LightningCheck.REVEAL, t);
                // 揭晓前的蓄电完全一致。揭晓后命中也只蓄势，到 Strike 才落雷。
                if (t >= LightningCheck.REVEAL && !check.hit()) {
                    style = LightningStyle.of(state.power(), check.displayPower());
                    charge = 1 - smooth(0, .52, check.release());
                    release = Math.pow(Math.sin(Math.PI * check.release()), 2);
                }
            }
        }
        double wave = paused ? 0 : Math.floorMod(millis, 8600) * Math.PI / 4300;
        double angle = layout.hand(from).angle() + sweep * distance;
        var radial = ray(angle);
        // 角椅距桌心较远。跨空椅时只在起落两端的 45° 内伸向角位，沿桌边保持正位半径。
        double span = Math.abs(sweep);
        double head = rim(span, distance, layout.chairDistance(from), layout.chairDistance(to), layout.chairDistance(0));
        double hand = rim(span, distance, layout.hand(from).radius(), layout.hand(to).radius(), layout.hand(0).radius());
        double rise = (1 - smooth(.16, .94, summon)) * 1.55 + .24 * disperse;
        double hover = .028 * Math.sin(wave) - .045 * charge + .04 * release;
        // 以桌面为基准，保证云底与坐姿头顶之间留有空气，主雷结束前保持云底稳定。
        Vec3 cloud = center.add(radial.scale(head)).add(0, CLOUD_BASE + rise + hover, 0);
        Vec3 foot = center.add(radial.scale(hand - .16)).add(0, .009, 0);
        double flash = strike != null && strike.outcome() == StrikeOutcome.HAND_STRIKE
                ? StrikePulse.sample(strike.power(), strike.progress()).light() : 0;
        return new StormFrame(style, cloud, foot, angle, summon, charge, release, disperse, wave, flash, trail);
    }

    private static double rim(double span, double distance, double from, double to, double side) {
        double corner = Math.PI / 4;
        if (span <= corner) return Mth.lerp(distance, from, to);
        double leaving = smooth(0, corner, span * distance);
        double arriving = smooth(0, corner, span * (1 - distance));
        return side + (from - side) * (1 - leaving) + (to - side) * (1 - arriving);
    }

    static Vec3 ray(double angle) {
        return new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }

    static double smooth(double start, double end, double value) {
        double t = Math.max(0, Math.min(1, (value - start) / (end - start)));
        return t * t * (3 - 2 * t);
    }
}
