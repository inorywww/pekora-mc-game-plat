package dev.gameplat.devpair.trio.storm;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight.FlightKind;
import dev.gameplat.common.client.colorcards.tabletop.animation.PlaybackFrame;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene.LightningPhase;
import dev.gameplat.common.client.colorcards.tabletop.weather.StormSky;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.PublicWheel;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import dev.gameplat.forge.GamePlat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 在 W-19 三端同步检查之外采样实际渲染帧。只用本机公开动作判断先后，终局才核对 B 新牌。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class StormClient {
    private static final Logger LOG = LogUtils.getLogger();
    private static StormClient current;
    private final BlockPos center;
    private final UUID round;
    private final WheelCase example;
    private final String role;
    private final boolean views;
    private final SkyProbe weather;
    private final long started = Util.getMillis();
    private final Set<String> shots = new HashSet<>();
    private boolean spin, locked, passed, charge, revealed, struck, dealt, darkened, launched;
    private int drawStart = -1;

    private StormClient(BlockPos center, UUID round, WheelCase example, String role, boolean views) {
        this.center = center;
        this.round = round;
        this.example = example;
        this.role = role;
        this.views = views;
        weather = new SkyProbe(role, example);
    }

    public static void begin(BlockPos center, UUID round, WheelCase example, String role, boolean views) {
        current = new StormClient(center, round, example, role, views);
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent event) {
        var test = current;
        if (test == null || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var dim = mc.level.dimension().location();
        if (ClientTabletops.at(dim, test.center).filter(t -> t.roundId().equals(test.round)).isEmpty()) return;
        long now = Util.getMillis();
        test.check(now - test.started < (test.views ? 28000 : 12000), "timeout");
        var scene = ClientTabletops.sceneAt(dim, test.center, now).orElseThrow();
        var wheel = ClientTabletops.wheelAt(dim, test.center, now).orElse(null);
        if (wheel != null) test.wheel(wheel, ClientTabletops.playbackAt(dim, test.center, now).orElse(null));
        test.sample(scene, wheel);
    }

    private void wheel(PublicWheel wheel, PlaybackFrame frame) {
        check(example.wheel(), "unexpected wheel");
        if (wheel.stage() == Stage.SPIN) {
            check(wheel.sector() < 0 && wheel.rolled() == CardColor.NONE && !locked, "early sector");
            spin = true;
            if (wheel.elapsedMillis() >= 1850) grab("FAST");
        }
        if (wheel.stage() == Stage.BRAKE) {
            check(spin && !locked && wheel.rolled() == CardColor.NONE, "early draw during braking");
            if (wheel.elapsedMillis() >= 500) grab("BRAKE");
            if (wheel.elapsedMillis() >= 920) grab("BEFORE_STOP");
        }
        if (wheel.stage() != Stage.DEAL) return;
        if (wheel.elapsedMillis() >= 110) grab("PRIZE");
        if (wheel.elapsedMillis() >= 1390) grab("FOLD");
        if (frame == null) return;
        check(spin, "missing spin");
        // +0 单独保留停针提示。有牌时 Drew 与停针使用同一个起点，不能串入以前的 160 ms。
        if (example.first == 0) {
            check(frame.events().get(0) instanceof CardEffect.WheelStopped && frame.durationMillis() == 160,
                    "missing zero hold");
        } else {
            check(frame.events().get(0) instanceof PublicAction.Drew draw && draw.count() == example.first,
                    "wrong wheel draw");
            drawStart = wheel.elapsedMillis() - frame.elapsedMillis();
            check(Math.abs(drawStart) <= 2, "late wheel draw " + drawStart);
        }
        locked = true;
    }

    private void sample(TabletopScene scene, PublicWheel wheel) {
        var atmosphere = StormSky.current();
        weather.sample(scene, atmosphere, Util.getMillis());
        boolean sky = atmosphere.intensity() > 0;
        if (role.equals("c") || example.power == 0) check(!sky, "sky without seat or cloud");
        check(StormSky.onTable(center) == sky, "seat cloud visibility");
        if (sky) check(!StormSky.onTable(center.east(6)), "neighbor cloud visible");
        scene.penaltyEffect().ifPresent(effect -> {
            check(example == WheelCase.COMBO && !passed && effect.amount() == 2, "wrong penalty");
            launched = true;
        });
        scene.lightning().filter(cloud -> cloud.phase() == LightningPhase.PASSING).ifPresent(cloud -> {
            check(!charge && cloud.chair() == 3 && cloud.targetChair() == 0 && cloud.clockwise()
                    && cloud.summoned() == (example == WheelCase.SUMMON) && cloud.power() == example.power,
                    "wrong transfer");
            check(wheel == null || wheel.stage() == Stage.PASS, "wrong wheel transfer");
            check(launched == (example == WheelCase.COMBO), "launch order");
            passed = true;
            if (!cloud.summoned() && cloud.progress() > .12f) grab("PASS_EARLY");
            if (!cloud.summoned() && cloud.progress() > .33f) grab("PASS_MID");
            if (!cloud.summoned() && cloud.progress() > .79f) grab("PASS_LATE");
            if (cloud.progress() > .52f) grab(cloud.summoned() ? "SUMMON" : "CLOUD");
        });
        scene.lightningCheck().ifPresent(bolt -> {
            check(passed && !struck && bolt.chair() == 0 && (wheel == null || wheel.stage() == Stage.SODA),
                    "wrong check order");
            boolean reveal = bolt.progress() >= .5f;
            boolean hit = reveal && example.second > 0;
            check(bolt.hit() == hit && bolt.powerAfter() == (reveal && !hit ? example.retainedPower() : example.power),
                    "early or wrong result");
            if (reveal) revealed = true;
            else charge = true;
            if (sky) darkened = true;
            if (bolt.progress() > .18f && !reveal) grab("CHARGE");
            if (bolt.progress() > .36f && !reveal) grab("CHARGE_LATE");
            if (example.power >= 6 && bolt.progress() >= .44f) grab("IN_CLOUD");
            if (example.power >= 6 && bolt.progress() >= .58f) grab("IN_CLOUD_FADE");
            if (reveal && !hit) grab("MISS");
            if (bolt.progress() > .85f && !hit) grab("MISS_LATE");
        });
        scene.lightningStrike().ifPresent(strike -> {
            check(revealed && strike.chair() == 0 && strike.actualDraw() == example.second
                    && strike.power() == example.power && strike.showpiece() == example.showpiece(), "wrong strike");
            if (example == WheelCase.COMBO) check(scene.penaltyOpacity() == .38f
                    && scene.indicators().penalty() == 2, "lost concurrent penalty");
            struck = true;
            if (strike.progress() >= .19f) grab("MAIN");
            if (strike.progress() > .28f) grab("STRIKE");
            if (strike.power() >= 5 && strike.progress() >= .43f) grab("REFLASH");
            if (strike.power() == 8 && strike.progress() >= .61f) grab("REFLASH_2");
        });
        if (revealed && scene.lightningCheck().isEmpty() && example.second == 0
                && scene.lightning().isPresent()) grab("MISS_HELD");
        if (struck && dealt && scene.lightningStrike().isEmpty() && sky && atmosphere.visibility() < .50f) {
            grab("RECOVERY");
        }
        for (var flight : scene.flights()) {
            if (flight.kind() != FlightKind.DRAW) continue;
            check(flight.face().isEmpty() && flight.hand().chairIndex() == 0, "wrong private flight");
            if (wheel != null && wheel.stage() == Stage.DEAL) {
                check(example.first > 0 && locked, "unexpected first draw");
            } else {
                check(struck && example.second > 0, "draw before strike");
                dealt = true;
                grab("LIGHTNING_DRAW");
            }
        }
    }

    public static void finish(ColorCardsSnapshot view, int count) {
        current.verify(view, count);
        current = null;
    }

    private void verify(ColorCardsSnapshot view, int count) {
        boolean cloud = example.power > 0;
        boolean held = cloud && example.second == 0;
        check(spin == example.wheel() && locked == spin && passed == cloud && charge == cloud && revealed == cloud,
                "incomplete sequence");
        check(struck == (example.second > 0) && struck == dealt && count == 5 + example.first + example.second,
                "wrong final draw");
        var finalSky = StormSky.current();
        weather.verify(finalSky);
        boolean active = finalSky.intensity() > 0;
        check(darkened == (cloud && !role.equals("c")) && active == (held && !role.equals("c")), "wrong local sky");
        var mc = Minecraft.getInstance();
        var scene = ClientTabletops.sceneAt(mc.level.dimension().location(), center).orElseThrow();
        check(scene.lightning().isPresent() == held, "wrong steady cloud");
        if (held) {
            var bolt = scene.lightning().orElseThrow();
            check(bolt.power() == example.retainedPower() && bolt.chair() == 0 && !bolt.hit(), "wrong held power");
        }
        if (example == WheelCase.COMBO) {
            check(scene.penaltyOpacity() == 1 && scene.indicators().penalty() == 2, "unrestored penalty");
            if (role.equals("b")) {
                var decision = view.personal().orElseThrow().decision().orElseThrow();
                check(!decision.automatic() && decision.playable().stream().anyMatch(c -> c.id().equals("red/reverse/2")),
                        "new defense unavailable");
            }
        }
        LOG.info("[GF6] {} {} round={} first={} drawStart={}ms second={} total={} showpiece={} sky={} held={} shots={}",
                role, example, round, example.first, drawStart, example.second, count, example.showpiece(), darkened, active, shots);
    }

    private void grab(String stage) {
        if (views && !(role.equals("b") && stage.equals("STRIKE")) || !shots.add(stage)) return;
        String name = (views ? round.toString() : "GF6_" + example) + "_" + stage + ".png";
        var mc = Minecraft.getInstance();
        var sky = StormSky.current();
        var scene = ClientTabletops.sceneAt(mc.level.dimension().location(), center).orElseThrow();
        LOG.info("[GF6] SAMPLE {} {} {} intensity={} power={} flash={} visibility={} strike={}",
                role, example, stage, sky.intensity(), sky.power(), sky.flash(), sky.visibility(),
                scene.lightningStrike().map(TabletopScene.LightningStrike::progress).orElse(-1f));
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> LOG.info("[GF6] FRAME {} {}", role, name));
    }

    private void check(boolean ok, String detail) {
        if (!ok) throw new IllegalStateException("GF6 " + role + " " + example + " " + detail);
    }
}
