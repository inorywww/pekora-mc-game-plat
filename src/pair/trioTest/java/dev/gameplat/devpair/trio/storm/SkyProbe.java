package dev.gameplat.devpair.trio.storm;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.weather.StormSky;
import dev.gameplat.common.client.colorcards.tabletop.weather.StormTextures;
import dev.gameplat.common.client.effect.FlowMaterial;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

/** 从真实绘制帧读取天空值。命中后的清场独立于开牌、发牌和操作开放，不能用 OPEN 当作天空结束。 */
final class SkyProbe {
    private static final Logger LOG = LogUtils.getLogger();
    private static final float[] BASE = {.45f, .52f, .60f, .68f, .76f, .83f, .90f};

    private final String role;
    private final WheelCase example;
    private final boolean seated;
    private int frames, crossing, retained;
    private float previous, peakFlash;
    private long struckAt, clearedAt;
    private boolean fading;

    SkyProbe(String role, WheelCase example) {
        this.role = role;
        this.example = example;
        seated = !role.equals("c");
        var mc = Minecraft.getInstance();
        var textures = StormTextures.current();
        var particles = mc.options.particles().get();
        LOG.info("[GF6] MATERIAL {} {} shader={} banks={} scud={} particles={} billow={} day={} rain={} thunder={}",
                role, example, FlowMaterial.available(), textures.banks().isPresent(), textures.scud().isPresent(), particles,
                textures.billow().isPresent(), mc.level.getDayTime(), mc.level.isRaining(), mc.level.isThundering());
    }

    void sample(TabletopScene scene, StormSky sky, long now) {
        frames++;
        float value = sky.intensity();
        if (!seated || example.power == 0) {
            check(value == 0 && sky.power() == 0 && sky.flash() == 0 && sky.visibility() == 0,
                    "private sky visible");
            return;
        }
        peakFlash = Math.max(peakFlash, sky.flash());
        if (scene.lightningStrike().isPresent() && struckAt == 0) struckAt = now;
        if (struckAt != 0) {
            check(value <= previous + .003f, "lightning restarted after contact");
            if (scene.lightningStrike().isEmpty() && sky.visibility() > 0 && sky.visibility() < 1) {
                fading = true;
                check(sky.flash() == 0, "replayed strike during recovery");
            }
            if (value == 0 && clearedAt == 0) clearedAt = now;
        } else if (scene.lightning().isPresent()) {
            var cloud = scene.lightning().orElseThrow();
            check(previous <= value + .003f, "sky lightened during transfer or miss");
            if (cloud.phase() == TabletopScene.LightningPhase.PASSING) {
                crossing++;
                if (!cloud.summoned()) check(Math.abs(value - base(example.power)) < .002f,
                        "transfer strength changed");
            }
            if (scene.lightningCheck().isPresent()) {
                var check = scene.lightningCheck().orElseThrow();
                if (check.progress() < TabletopScene.LightningCheck.REVEAL - .035f) {
                    check(sky.flash() == 0 && Math.abs(sky.power() - example.power) < .002f,
                            "pre-reveal sky leaked outcome");
                }
                if (!check.hit() && check.progress() >= .55f) retained++;
            }
        }
        previous = value;
    }

    void verify(StormSky sky) {
        if (seated && example.power > 0) {
            check(crossing > 0, "no transfer frames");
            if (example.second > 0) {
                check(fading && peakFlash > 0 && clearedAt > struckAt, "missing strike or recovery");
                long duration = clearedAt - struckAt;
                // 首帧和末帧各允许一次低帧率采样误差。
                check(duration >= 1500 && duration <= 2000, "recovery took " + duration + " ms");
            } else {
                check(retained > 0 && peakFlash == 0, "missing miss or false flash");
                check(Math.abs(sky.intensity() - base(example.retainedPower())) < .002f
                        && Math.abs(sky.power() - example.retainedPower()) < .002f && sky.visibility() == 1,
                        "weakened held cloud");
            }
        }
        LOG.info("[GF6] SKY {} {} frames={} passing={} miss={} peak={} recovery={}ms end={}",
                role, example, frames, crossing, retained, peakFlash, clearedAt - struckAt, sky);
    }

    private static float base(int power) {
        return BASE[power - 2];
    }

    private void check(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException("GF6 sky " + role + " " + example + " " + reason
                + " previous=" + previous + " now=" + StormSky.current());
    }
}
