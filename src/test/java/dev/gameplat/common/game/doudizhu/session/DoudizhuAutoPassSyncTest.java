package dev.gameplat.common.game.doudizhu.session;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.PokerCodec;
import dev.gameplat.common.game.doudizhu.persistence.DoudizhuNbt;
import dev.gameplat.common.game.doudizhu.sync.DoudizhuViews;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.games.doudizhu.round.RoundSnapshot;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.engine.games.doudizhu.round.Action.PASS;
import static dev.gameplat.engine.games.doudizhu.round.Action.PLAY;
import static org.junit.Assert.*;

public class DoudizhuAutoPassSyncTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final BlockPos POS = new BlockPos(11, 70, -1);
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID(), C = UUID.randomUUID();
    private static final List<Member> MEMBERS = List.of(new Member(A, 3, 0), new Member(B, 2, 1), new Member(C, 0, 2));
    private final AtomicLong clock = new AtomicLong();

    private DoudizhuSession lead(long seed, String... cards) {
        var game = DoudizhuSession.start(UUID.randomUUID(), MEMBERS, Map.of(A, "甲", B, "乙", C, "丙"),
                seed, clock::get, () -> fail("unexpected settlement"), () -> {});
        var round = game.round();
        // 固定种子，前两轮都不叫，A 被指定为地主。
        for (int i = 0; i < 30 && round.phase() != Phase.LEAD; i++) round.advance(round.remainingMillis());
        assertTrue(game.act(A, round.window(), PLAY, Arrays.stream(cards).map(PokerCard::fromId).toList()));
        assertEquals(Phase.PLAY_PAUSE, round.phase());
        return game;
    }

    @Test
    public void publicTableAndLandlordPacketsCannotDistinguishWhoHoldsTheBigJoker() {
        // 甲出小王。乙无解、丙有大王。对照组仅对调两家农民的手牌，甲和公开信息应完全相同。
        var blocked = lead(12, "small_joker");
        var s = blocked.round().snapshot();
        var swapped = new RoundSnapshot(s.openingSeat(), s.redealSeed(), s.forcedSeat(), s.dealNumber(),
                s.phase(), s.remainingMillis(), s.bids(), s.choices(),
                Map.of(0, s.hands().get(0), 1, s.hands().get(2), 2, s.hands().get(1)),
                s.bottom(), s.played(), s.turn());
        var legal = DoudizhuSession.restore(blocked.tableId(), blocked.roundId(), blocked.bindings(), swapped,
                () -> fail("unexpected settlement"), () -> {});
        for (var member : MEMBERS) assertTrue(legal.updatePresence(member.playerId(), Presence.SEATED));
        assertEquals(table(legal), table(blocked));
        for (int seconds = 40; seconds >= 38; seconds--) {
            legal.round().advance(1_000);
            blocked.round().advance(1_000);
            var board = table(blocked);
            assertEquals(table(legal), board);
            assertEquals("FOLLOW", board.phase());
            assertEquals(seconds, board.seconds());
            assertTrue(board.seats().get(1).acting());
            assertFalse(board.seats().get(1).passed());
            var auto = received(blocked, B);
            assertEquals(Set.of(PASS), auto.actions());
            assertTrue(auto.automaticPass());
            assertEquals(blocked.round().window(), auto.window());
            assertEquals(Set.of(PLAY, PASS), received(legal, B).actions());
            assertFalse(received(legal, B).automaticPass());
            assertTrue(received(blocked, C).actions().isEmpty());
            assertFalse(received(blocked, C).automaticPass());
            var actual = received(blocked, A);
            assertFalse(actual.automaticPass());
            var expected = received(legal, A);
            // 读档会重建请求序号。除这两个随机值外比较解码后的整份对手视图。
            assertEquals(new DoudizhuView(expected.board(), expected.self(), expected.hand(), expected.actions(),
                    actual.window(), actual.revision(), expected.canResume(), expected.canYield(), expected.canClear(),
                    expected.replacements(), expected.result()), actual);
        }
        blocked.round().advance(999);
        assertFalse(table(blocked).seats().get(1).passed());
        blocked.round().advance(1);
        assertTrue(table(blocked).seats().get(1).passed());
        assertEquals(Set.of(PLAY, PASS), received(blocked, C).actions());
        assertEquals(40, table(blocked).seconds());
    }

    @Test
    public void onlyTheActingSeatGetsSubsecondPrecisionOnReconnect() {
        var blocked = lead(12, "small_joker");
        blocked.round().advance(1000);
        var start = received(blocked, B);
        blocked.round().advance(837);
        var actor = received(blocked, B);
        assertEquals(start, actor); // 同一秒内不因毫秒变化重发整份视图。
        assertTrue(actor.automaticPass());
        var remaining = blocked.round().publicRemainingMillis();
        assertEquals(837, DoudizhuUpdate.sample(actor, true, remaining).elapsedInSecond());
        for (var other : List.of(A, C)) {
            var waiting = received(blocked, other);
            assertEquals(0, DoudizhuUpdate.sample(waiting, false, remaining).elapsedInSecond());
            assertThrows(IllegalArgumentException.class, () -> new DoudizhuUpdate(Optional.of(waiting), true, 837));
        }
    }

    @Test
    public void clickingBeforeOrAtTheDeadlineAdvancesExactlyOneSeat() {
        for (long delay : List.of(0L, 2_999L, 3_000L)) {
            var game = lead(11, "big_joker");
            clock.addAndGet(1_000);
            game.tick();
            long token = received(game, B).window();
            assertFalse(game.act(C, token, PASS, List.of()));
            assertFalse(game.act(B, token, PASS, List.of(game.round().hand(1).get(0))));
            clock.addAndGet(delay);
            // act 先按真实时钟结算。到期前立即过牌，到期同刻或重复的请求已失效。
            assertEquals(delay < 3_000, game.act(B, token, PASS, List.of()));
            assertFalse(game.act(B, token, PASS, List.of()));
            assertFalse(game.act(C, token, PASS, List.of()));
            assertEquals(3_000, game.round().remainingMillis());
            var second = received(game, C);
            assertTrue(second.automaticPass());
            assertEquals(Set.of(PASS), second.actions());
            assertNotEquals(token, second.window());
            assertFalse(game.act(B, second.window(), PASS, List.of()));
            assertTrue(table(game).seats().get(1).passed());
            assertFalse(table(game).seats().get(2).passed());
            clock.addAndGet(3_000);
            game.tick();
            assertEquals(Phase.LEAD, game.round().phase());
            assertEquals(Set.of(PLAY), received(game, A).actions());
            assertEquals(45, table(game).seconds());
        }
    }

    @Test
    public void breakingTableDuringAutoPassDropsClockAndRejectsOldWindowOnNextTable() {
        var game = lead(11, "big_joker");
        clock.addAndGet(1000);
        game.tick();
        assertEquals(Phase.AUTO_PASS, game.round().phase());
        var snapshot = new CompoundTag();
        snapshot.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, DoudizhuNbt.write(game));
        var storage = new TableMatchStorage(Doudizhu.GAME.id());
        storage.load(game.tableId(), snapshot, () -> fail("Unfinished game scored"), () -> {});
        long old = storage.latestSession(DoudizhuSession.class).orElseThrow().round().window();
        storage.clear();
        assertTrue(storage.activeSeats().isEmpty());
        var saved = new CompoundTag();
        storage.save(saved);
        assertFalse(saved.contains(TableMatchStorage.KEY_MATCH_SNAPSHOT));
        storage.start(UUID.randomUUID(), MEMBERS, Map.of(), 11, () -> fail(), () -> {});
        var next = storage.latestSession(DoudizhuSession.class).orElseThrow();
        assertNotEquals(game.roundId(), next.roundId());
        assertFalse(next.act(B, old, PASS, List.of()));
    }

    @Test
    public void pausedWaitKeepsItsClockAndOnlyTheCurrentOperatorCanConfirm() throws Exception {
        var game = lead(11, "big_joker");
        clock.addAndGet(1_000);
        game.tick();
        long beforePause = received(game, B).window();
        clock.addAndGet(1_250);
        for (var member : MEMBERS) assertTrue(game.updatePresence(member.playerId(), Presence.OFFLINE));
        assertTrue(game.paused());
        clock.addAndGet(60_000);
        game.tick();
        var restored = DoudizhuNbt.read(game.tableId(), DoudizhuNbt.write(game), () -> {}, () -> {});
        assertTrue(restored.paused());
        assertEquals(1_750, restored.round().remainingMillis());
        assertNotEquals(beforePause, restored.round().window());
        assertTrue(game.updatePresence(A, Presence.SEATED));
        assertTrue(game.updatePresence(B, Presence.SEATED));
        assertTrue(received(game, B).actions().isEmpty());
        assertFalse(received(game, B).automaticPass());
        assertFalse(game.act(B, received(game, B).window(), PASS, List.of()));
        assertTrue(game.updatePresence(C, Presence.SEATED));
        assertFalse(game.paused());
        assertFalse(game.act(B, beforePause, PASS, List.of()));
        long beforeReplace = received(game, B).window();
        assertTrue(game.updatePresence(B, Presence.OFFLINE));
        var next = UUID.randomUUID();
        assertTrue(game.takeOverSeat(1, next, "丁", true));
        var view = received(game, next);
        assertEquals(1_750, game.round().remainingMillis());
        assertEquals(39, view.board().seconds());
        assertEquals(Set.of(PASS), view.actions());
        assertTrue(view.automaticPass());
        assertFalse(game.act(B, view.window(), PASS, List.of()));
        assertFalse(game.act(next, beforeReplace, PASS, List.of()));
        clock.addAndGet(1_749);
        game.tick();
        assertTrue(received(game, next).automaticPass());
        assertTrue(game.act(next, view.window(), PASS, List.of()));
        assertFalse(game.act(next, view.window(), PASS, List.of()));
        assertTrue(received(game, C).automaticPass());
        assertEquals(3_000, game.round().remainingMillis());
    }

    @Test
    public void fourSecondNbtWaitIsCappedWithoutReplayingTheCardOrExposingExtraTime() throws Exception {
        var game = lead(11, "big_joker");
        game.round().advance(1_000);
        var tag = DoudizhuNbt.write(game);
        tag.putLong("RemainingMs", 4_000);
        var loaded = DoudizhuNbt.read(game.tableId(), tag, () -> {}, () -> {});
        assertTrue(loaded.paused());
        assertEquals(3_000, DoudizhuNbt.write(loaded).getLong("RemainingMs"));
        for (var member : MEMBERS) assertTrue(loaded.updatePresence(member.playerId(), Presence.SEATED));
        assertEquals(40, table(loaded).seconds());
        assertTrue(received(loaded, B).automaticPass());
        loaded.round().advance(2_999);
        assertFalse(table(loaded).seats().get(1).passed());
        loaded.round().advance(1);
        assertTrue(received(loaded, C).automaticPass());
        assertEquals(game.round().played(), loaded.round().played());
    }

    @Test
    public void oldRocketDisplayResumesFromTwoAndAHalfSecondsWithoutPlayingItTwice() throws Exception {
        var game = lead(33, "big_joker", "small_joker");
        var tag = DoudizhuNbt.write(game);
        assertEquals(2_000, tag.getLong("RemainingMs"));
        tag.putLong("RemainingMs", 2_500);
        var loaded = DoudizhuNbt.read(game.tableId(), tag, () -> {}, () -> {});
        for (var member : MEMBERS) assertTrue(loaded.updatePresence(member.playerId(), Presence.SEATED));
        loaded.round().advance(2_499);
        assertEquals(Phase.PLAY_PAUSE, loaded.round().phase());
        loaded.round().advance(1);
        assertEquals(Set.of(PLAY), received(loaded, A).actions());
        assertEquals(45, table(loaded).seconds());
        assertEquals(game.round().played(), loaded.round().played());
        assertEquals(1, loaded.round().bombs());
    }

    private static DoudizhuBoard table(DoudizhuSession game) {
        var board = DoudizhuViews.board(WORLD, POS, game);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            PokerCodec.writeTable(new DoudizhuTableUpdate(WORLD, POS, Optional.of(board)), buf);
            var result = PokerCodec.readTable(buf).board().orElseThrow();
            assertFalse(buf.isReadable());
            assertEquals(board, result);
            return result;
        } finally {
            buf.release();
        }
    }

    private static DoudizhuView received(DoudizhuSession game, UUID player) {
        var view = DoudizhuViews.project(game, DoudizhuViews.board(WORLD, POS, game), player,
                true, false, (a, b) -> false, (a, b) -> false);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var update = DoudizhuUpdate.sample(view.orElseThrow(), false, game.round().publicRemainingMillis());
            PokerCodec.writeView(update, buf);
            var result = PokerCodec.readView(buf);
            assertFalse(buf.isReadable());
            assertEquals(update, result);
            return result.view().orElseThrow();
        } finally {
            buf.release();
        }
    }
}
