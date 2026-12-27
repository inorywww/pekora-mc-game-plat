package dev.gameplat.common.client.colorcards.tabletop.weather;

import dev.gameplat.common.client.effect.EffectFrame;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;

import javax.annotation.Nullable;

/** 天空只跟随世界的光线和本桌的天气。转头、换席和传云都不重定位云层。 */
record StormView(StormSky sky, float daylight, float rain, long time) {
    static final double TURN = Math.PI * 2;

    @Nullable static StormView capture(StormSky sky) {
        if (sky.intensity() <= 0) return null;
        var level = Minecraft.getInstance().level;
        if (level == null) return null;
        return new StormView(sky, level.getSkyDarken(1), level.getRainLevel(1),
                EffectFrame.time(Util.getMillis()));
    }

    float phase(long period) {
        return (float) (Math.floorMod(time, period) * TURN / period);
    }

    float strength() {
        return Math.max(0, (sky.power() - 2) / 6);
    }

    float light() {
        return .32f + .68f * daylight - .055f * rain;
    }

    // 远处云间偶有微光。频率不由命中结果决定，多个慢周期叠加避免机械闪烁。
    double sheetLight() {
        double a = Math.sin(phase(13200)) * .62 + Math.sin(phase(5700) + .82) * .38;
        return .045 * StormSky.ease((sky.power() - 3) / 5) * StormSky.ease((float) ((a - .72) / .28)) + .14 * sky.flash();
    }
}
