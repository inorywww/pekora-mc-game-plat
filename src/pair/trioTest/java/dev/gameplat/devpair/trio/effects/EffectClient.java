package dev.gameplat.devpair.trio.effects;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.colorcards.tabletop.animation.CardFlight;
import dev.gameplat.common.client.colorcards.tabletop.bloom.BloomAssets;
import dev.gameplat.common.client.colorcards.tabletop.scene.TabletopScene;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.devpair.trio.flight.FlightInput;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.forge.GamePlat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 三端分别从本地收到的公开桌面取样。A 才模拟操作，C 无私人快照。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class EffectClient {
    private static final Logger LOG = LogUtils.getLogger();
    private static EffectClient current;
    private final UUID round;
    private final BlockPos center;
    private final EffectCase example;
    private final String role;
    private final FlightInput input;
    private final ColorChoice choice = new ColorChoice();
    private final Set<String> shots = new HashSet<>();
    private final long start = Util.getMillis();
    private final int source, target;
    private long pending, landed;
    private boolean played, before, after, bonus, banner, ribbon, backs, face, color, won;

    private EffectClient(BlockPos center, ColorCardsTabletop table, EffectCase example, String role) {
        round = table.roundId();
        this.center = center;
        this.example = example;
        this.role = role;
        input = role.equals("a") ? new FlightInput(example.card()) : null;
        source = table.hands().stream().filter(h -> h.chairIndex() == 3).findFirst().orElseThrow().seat();
        target = table.hands().stream().filter(h -> h.chairIndex() == 0).findFirst().orElseThrow().seat();
        check(table.turn().orElseThrow().seat() == source && table.piles().faceColor() == example.initial(), "setup");
        if (example.choice()) checkBloomResources(Minecraft.getInstance());
    }

    private void checkBloomResources(Minecraft mc) {
        // C 已执行资源重载。缺一项时产品会回退，专项联调要明确识别该情况。
        var assets = BloomAssets.current();
        check(assets.sheet().isPresent(), "missing bloom sheet");
        check(assets.wheat().isPresent(), "missing wheat model");
        for (var color : List.of("red", "yellow", "blue", "green")) {
            var id = ResourceLocation.tryBuild(GamePlat.MOD_ID, "color_cards.bloom_" + color);
            var sounds = mc.getSoundManager().getSoundEvent(id);
            check(sounds != null && sounds.getWeight() > 0, "missing sound event " + id);
        }
        LOG.info("[GF4] ASSETS {} {} sheet={} wheat=true bloomSounds=4", role, example, assets.sheet().orElseThrow());
    }

    public static void begin(BlockPos center, ColorCardsTabletop table, EffectCase example, String role) {
        current = new EffectClient(center, table, example, role);
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Pre event) {
        var test = current;
        if (test == null || test.input == null || !(event.getScreen() instanceof ColorCardsScreen screen)) return;
        var mc = Minecraft.getInstance();
        if (!mc.isWindowActive() || mc.getOverlay() != null) return;
        ClientColorCards.current().filter(v -> test.round.equals(v.roundId()) && v.personal().isPresent()).ifPresent(v -> {
            if (!test.choice.render(event, screen, v, test.example)) test.input.render(event, screen, v);
        });
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent event) {
        var test = current;
        if (test == null || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var dim = mc.level.dimension().location();
        var table = ClientTabletops.at(dim, test.center).filter(t -> t.roundId().equals(test.round)).orElse(null);
        if (table == null) return;
        long now = Util.getMillis();
        var scene = ClientTabletops.sceneAt(dim, test.center, now).orElse(null);
        if (scene == null) return;
        var frame = ClientTabletops.playbackAt(dim, test.center, now).orElse(null);
        if (frame != null && (scene.reverseEffect().isPresent() || scene.skipEffect().isPresent()
                || scene.colorSpread().isPresent())) {
            test.check(frame.durationMillis() == 800, "effect length");
        }
        if (frame != null && frame.events().get(0) instanceof PublicAction.Played play) {
            test.check(play.kind() == test.example.kind && play.seat() == test.source, "unexpected public face");
            if (test.example.kind == CardKind.CLEAR_COLOR) {
                int extra = test.example.extra;
                test.check(frame.durationMillis() == (extra == 0 ? 300 : extra <= 2 ? 600 : 800), "clear length");
                test.check(frame.events().size() == 2 && frame.events().get(1).equals(
                        new PublicAction.Cleared(test.source, test.example.extra + 1)), "public clear count");
            }
            test.played = true;
        }
        test.observe(mc, scene, now);
        if (test.example.extra > 0 && ClientTabletops.impactAt(dim, test.center, now).clearColor() == test.example.color
                && scene.roundEndEffect().isEmpty()) test.grab(mc, "WAVE");
    }

    private void observe(Minecraft mc, TabletopScene scene, long now) {
        if (input != null && example.choice()) choice.capture(now, label -> grab(mc, label));
        scene.reverseEffect().ifPresent(reverse -> {
            check(example == EffectCase.REVERSE && reverse.returning() && !reverse.clockwise() && !reverse.defense()
                    && reverse.sourceChair() == 3 && reverse.targetChair() == 0 && reverse.arrivalChair() == 3, "reverse");
            boolean first = reverse.progress() < .5f;
            check(scene.visualClockwise() == first, "ring direction");
            before |= first;
            after |= !first;
            if (reverse.progress() >= .36f) grab(mc, "FLIP");
            if (reverse.progress() >= .49f) grab(mc, "CROSS");
            if (reverse.progress() >= .78f) grab(mc, "RETURN");
        });
        scene.bonusNotice().ifPresent(notice -> {
            check(example == EffectCase.REVERSE && notice.chair() == 3, "extra play");
            bonus = true;
        });
        scene.skipEffect().ifPresent(skip -> {
            check(example == EffectCase.SKIP && !skip.bypass() && skip.clockwise()
                    && skip.sourceChair() == 3 && skip.targetChair() == 0 && skip.nextChair() == 3, "skip");
            boolean stamped = skip.progress() >= TabletopScene.SkipEffect.STAMP;
            check(scene.stampedSeat() == (stamped ? target : -1), "avatar stamp");
            before |= !stamped;
            after |= stamped;
            if (skip.progress() >= .24f) grab(mc, "FALL");
            if (stamped) grab(mc, "STAMP");
            if (skip.progress() > .75f) grab(mc, "RETURN");
        });
        if (scene.piles().awaitingColor() && scene.colorSpread().isEmpty()) {
            check(example.choice() && !color && scene.piles().faceColor() == CardColor.NONE, "premature choice");
            if (pending == 0) pending = now;
            if (now - pending > 310) grab(mc, "PENDING");
        }
        scene.colorSpread().ifPresent(spread -> {
            check(example.choice() && pending > 0 && spread.color() == example.color, "wrong confirmed color");
            if (example == EffectCase.TIMEOUT) check(now - pending >= 9000, "early auto choice");
            color = true;
            captureBloom(mc, spread.progress());
        });
        scene.clearNotice().ifPresent(clear -> {
            check(example.kind == CardKind.CLEAR_COLOR && clear.totalRemoved() == example.extra + 1
                    && clear.color() == example.color, "clear notice");
            banner = true;
        });
        scene.clearRibbon().ifPresent(clear -> {
            check(example.extra > 0 && clear.chair() == 3 && clear.extra() == example.extra
                    && clear.color() == example.color, "clear ribbon");
            ribbon = true;
            if (clear.progress() >= .37f) grab(mc, "SWIRL");
            if (clear.progress() >= .59f) grab(mc, "WIND");
        });
        for (var card : scene.flights()) {
            if (card.kind() == CardFlight.FlightKind.CLEAR_BACK) {
                check(example.extra > 0 && card.face().isEmpty(), "exposed hidden card");
                backs = true;
            } else {
                var front = card.face().orElseThrow();
                check(front.kind() == example.kind && front.seat() == source, "unexpected face");
                face = true;
                if (example.kind == CardKind.CLEAR_COLOR && card.progress() > .65f) grab(mc, "SLAM");
            }
        }
        scene.roundEndEffect().ifPresent(end -> {
            check(example.winning() && face && end.winnerChair().orElseThrow() == 3, "premature end");
            won = true;
            if (end.progress() >= .38f) grab(mc, "WIN");
        });
    }

    private void captureBloom(Minecraft mc, float progress) {
        // 保留旧中帧文件名。每帧最多采一个阶段，避免掉帧时用同一张图填满多个阶段。
        String stage = progress >= .74f ? "BLOOM_LATE" : progress >= .50f ? "BLOOM"
                : progress >= .22f ? "BLOOM_EARLY" : null;
        if (stage == null || shots.contains(stage)) return;
        var camera = mc.gameRenderer.getMainCamera();
        LOG.info("[GF4] BLOOM {} {} {} color={} progress={} pitch={} yaw={}",
                role, example, stage, example.color, progress, camera.getXRot(), camera.getYRot());
        grab(mc, stage);
    }

    public static boolean tick(Minecraft mc, ColorCardsTabletop table, ColorCardsSnapshot view, boolean ready) {
        var test = current;
        test.check(Util.getMillis() - test.start < 19000, "timeout " + test.shots);
        if (!ready) return false;
        if (test.input != null) test.input.tick(mc, view, () -> test.grab(mc, "SELECTED"));
        if (!test.finished(mc, table, view)) return false;
        current = null;
        return true;
    }

    private boolean finished(Minecraft mc, ColorCardsTabletop table, ColorCardsSnapshot view) {
        if (view != null && role.equals("b")) {
            check(view.personal().flatMap(me -> me.decision()).filter(d -> d.actions().contains(Action.CHOOSE_COLOR))
                    .isEmpty(), "leaked choice");
        }
        if (!played || table.piles().awaitingColor() || table.turn().filter(t -> t.transitionMillis() > 0).isPresent()
                || ClientTabletops.playbackAt(mc.level.dimension().location(), center).isPresent()) return false;
        if (landed == 0) landed = Util.getMillis();
        if (Util.getMillis() - landed < 230) return false;
        check(face && example.winning() == won && example.winning() == (table.phase() == ColorCardsTabletop.Phase.SETTLED)
                && table.piles().kind() == example.kind && table.piles().faceColor() == example.color, "top or winner");
        check(example.choice() == color && (example.extra > 0) == backs && ribbon == backs
                && (example.kind == CardKind.CLEAR_COLOR) == banner, "effects");
        if (example.choice()) {
            check(shots.containsAll(List.of("BLOOM_EARLY", "BLOOM", "BLOOM_LATE")), "missing bloom stage " + shots);
        }
        boolean again = example == EffectCase.REVERSE || example == EffectCase.SKIP;
        check(before == again && after == again && bonus == (example == EffectCase.REVERSE), "turn effects");
        if (input != null) choice.verify(example);
        for (var hand : table.hands()) {
            int count = hand.seat() == source ? example.winning() ? 0 : 2 : 5;
            check(hand.count() == count, "hand count");
        }
        if (example.winning()) {
            if (view != null) check(view.settlement().isPresent(), "no settlement");
        } else {
            var turn = table.turn().orElseThrow();
            check(turn.seat() == (again ? source : target) && turn.clockwise() == (example != EffectCase.REVERSE)
                    && turn.penalty() == (example == EffectCase.DRAW_FOUR ? 4 : 0), "next seat");
            if (view != null) {
                var me = view.personal().orElseThrow();
                check(me.decision().isPresent() == (turn.seat() == me.seat()), "wrong decision recipient");
                if (input != null) {
                    check(me.hand().stream().map(Card::id).toList().equals(example.hand().subList(example.extra + 1,
                            example.hand().size())), "wrong retained cards");
                    boolean extraPlay = me.decision().filter(d -> !d.combinationsAllowed()
                            && d.actions().contains(Action.PASS_BONUS)).isPresent();
                    check(extraPlay == (example == EffectCase.REVERSE), "wrong bonus decision");
                }
            }
        }
        grab(mc, "LAND");
        LOG.info("[GF4] {} {} round={} top={} extra={} frames={}", role, example, round, table.piles(), example.extra, shots);
        return true;
    }

    private void check(boolean condition, String detail) {
        if (!condition) throw new IllegalStateException("GF4 " + role + " " + example + " " + detail);
    }

    private void grab(Minecraft mc, String label) {
        if (!shots.add(label)) return;
        String name = "GF4_" + example + "_" + label + ".png";
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> LOG.info("[GF4] FRAME {} {}", role, name));
    }
}
