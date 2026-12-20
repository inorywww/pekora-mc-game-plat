package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.client.colorcards.tabletop.playback.TabletopPlayback;
import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.*;

/**
 * 5.2.30 自动回归：验证播放/跳过/中断客户端动画不影响同种子权威结果，且服务端与引擎类不引用客户端类。
 */
public class AnimationDeterminismAndIsolationTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final BlockPos POS = BlockPos.ZERO;
    private static final UUID TABLE = new UUID(52, 30);
    private static final UUID A = new UUID(30, 1);
    private static final UUID B = new UUID(30, 2);
    private static final UUID C = new UUID(30, 3);

    @Test
    public void playingOrSkippingAnimationsProducesIdenticalMatchOutcomeForSameSeed() {
        for (long seed : new long[]{20261220L, 5230001L, 987654321L}) {
            var skipped = runMatch(seed, false);
            var animated = runMatch(seed, true);
            assertTrue("固定种子对局应在上限步数内结束", skipped.settled());
            assertEquals("播放或跳过动画不得改变总步数 (seed=" + seed + ")", skipped.steps(), animated.steps());
            assertEquals("播放或跳过动画不得改变每步权威公共状态 (seed=" + seed + ")", skipped.trace(), animated.trace());
            assertEquals("播放或跳过动画不得改变最终结算结果 (seed=" + seed + ")", skipped.settlementSummary(),
                    animated.settlementSummary());
            assertTrue("带动画对局应实际采样过客户端播放帧", animated.sampledFrames() > 0);
        }
    }

    @Test
    public void nonClientClassesDoNotReferenceClientPackages() throws IOException {
        List<Path> roots = List.of(
                Path.of("build/classes/java/main"),
                Path.of("engine/build/classes/java/main"));
        int checked = 0;
        for (Path root : roots) {
            if (!Files.isDirectory(root)) continue;
            try (var stream = Files.walk(root)) {
                for (Path file : stream.filter(p -> p.toString().endsWith(".class")).toList()) {
                    String rel = root.relativize(file).toString().replace('\\', '/');
                    // 客户端包及 Forge 网络路由（仅在 PLAY_TO_CLIENT 回调 lambda 中分发）除外。
                    if (rel.startsWith("dev/gameplat/common/client/")
                            || rel.startsWith("dev/gameplat/forge/client/")
                            || rel.startsWith("dev/gameplat/forge/network/ColorCardsNetwork")
                            || rel.startsWith("dev/gameplat/forge/network/RoomNetwork")) {
                        continue;
                    }
                    checked++;
                    String ascii = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
                    assertFalse("非客户端类不得引用 net.minecraft.client: " + rel,
                            ascii.contains("net/minecraft/client/"));
                    assertFalse("非客户端类不得引用 common.client: " + rel,
                            ascii.contains("dev/gameplat/common/client/"));
                    assertFalse("非客户端类不得引用 forge.client: " + rel,
                            ascii.contains("dev/gameplat/forge/client/"));
                }
            }
        }
        assertTrue("应至少核查 50 个服务端与引擎类，实际=" + checked, checked >= 50);
    }

    private record MatchTrace(boolean settled, int steps, String trace, String settlementSummary, int sampledFrames) {}

    private MatchTrace runMatch(long seed, boolean withAnimations) {
        long[] clock = {1_000L};
        var members = List.of(new Member(A, 0, 10), new Member(B, 1, 20), new Member(C, 2, 30));
        var random = RoundRandom.seeded(seed, List.of(10, 20, 30));
        var session = SessionFixture.start(TABLE, members, Map.of(), random, () -> clock[0], () -> {});

        var tracker = withAnimations ? new TabletopTracker() : null;
        var playback = withAnimations ? new TabletopPlayback() : null;
        long animTime = 0L;
        int sampledFrames = 0;
        var trace = new StringBuilder();

        if (withAnimations) {
            animTime = dispatchAndSample(session, tracker, playback, animTime, false);
        }

        // 先走过准备期（开局发牌保护窗口）。
        clock[0] += 5_000L;
        session.tick();
        if (withAnimations) {
            animTime = dispatchAndSample(session, tracker, playback, animTime, false);
            sampledFrames++;
        }

        int steps = 0;
        while (session.view(null).settlement().isEmpty() && steps < 400) {
            steps++;
            boolean acted = false;
            for (UUID player : List.of(A, B, C)) {
                var snap = session.view(player);
                var personal = snap.personal();
                if (personal.isEmpty() || personal.get().decision().isEmpty()) continue;
                var decision = personal.get().decision().get();
                var token = decision.token();
                if (decision.actions().contains(Action.CHOOSE_COLOR)) {
                    session.chooseColor(player, token, CardColor.RED);
                } else if (decision.actions().contains(Action.PLAY) && !decision.playable().isEmpty()) {
                    session.play(player, token, List.of(decision.playable().get(0).id()));
                } else if (decision.actions().contains(Action.ACCEPT_LIGHTNING)) {
                    session.act(player, token, Action.ACCEPT_LIGHTNING);
                } else if (decision.actions().contains(Action.ACCEPT_PENALTY)) {
                    session.act(player, token, Action.ACCEPT_PENALTY);
                } else if (decision.actions().contains(Action.PASS_BONUS)) {
                    session.act(player, token, Action.PASS_BONUS);
                } else if (decision.actions().contains(Action.DRAW)) {
                    session.act(player, token, Action.DRAW);
                } else {
                    clock[0] += 35_000L;
                    session.tick();
                }
                acted = true;
                break;
            }
            if (!acted) {
                clock[0] += 35_000L;
                session.tick();
            }
            var tabletop = session.tabletop();
            trace.append(steps).append(':')
                    .append(tabletop.phase()).append('|')
                    .append(tabletop.piles()).append('|')
                    .append(tabletop.turn()).append('|');
            for (var h : tabletop.hands()) {
                trace.append(h.seat()).append('=').append(h.count()).append(',');
            }
            trace.append('\n');

            if (withAnimations) {
                animTime = dispatchAndSample(session, tracker, playback, animTime, steps % 7 == 0);
                sampledFrames++;
            }
        }

        var settlement = session.view(null).settlement();
        String summary = settlement.map(s -> s.entries().stream()
                .map(e -> e.player() + ":" + e.outcome() + ":" + e.remaining())
                .toList().toString()).orElse("UNSETTLED");
        return new MatchTrace(settlement.isPresent(), steps, trace.toString(), summary, sampledFrames);
    }

    private static long dispatchAndSample(ColorCardsSession session, TabletopTracker tracker,
                                          TabletopPlayback playback, long animTime, boolean interruptMidway) {
        new TabletopDispatch(WORLD, POS, session).observe(tracker);
        long[] t = {animTime};
        tracker.flush(update -> {
            var bytes = new FriendlyByteBuf(Unpooled.buffer());
            try {
                update.encode(bytes);
                TabletopUpdate decoded = TabletopUpdate.decode(bytes);
                if (decoded.tabletop().isPresent()) {
                    playback.receive(decoded.tabletop().get(), decoded.actions(), t[0], decoded.opening());
                    for (int dt = 0; dt <= 400; dt += 50) {
                        assertNotNull(playback.scene(t[0] + dt));
                    }
                    if (interruptMidway) {
                        playback.interrupt();
                        assertNotNull(playback.scene(t[0] + 450));
                    }
                    t[0] += 500;
                }
            } finally {
                bytes.release();
            }
        });
        return t[0];
    }
}
