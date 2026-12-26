package dev.gameplat.common.game.doudizhu.stats;

import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.common.game.doudizhu.sync.DoudizhuViews;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.room.GameRoom.Member;
import dev.gameplat.engine.stats.MatchLedger;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;

import static dev.gameplat.engine.games.colorcards.Presence.*;
import static dev.gameplat.engine.games.doudizhu.round.Action.*;
import static org.junit.Assert.*;

public class DoudizhuHandoffTest {
    private static final UUID TABLE = new UUID(60, 0), A = new UUID(60, 1), B = new UUID(60, 2),
            C = new UUID(60, 3), NEXT = new UUID(60, 4);
    private static final List<Member> MEMBERS = List.of(new Member(A, 3, 0), new Member(B, 2, 1), new Member(C, 0, 2));
    private final TableMatchStorage table = new TableMatchStorage(Doudizhu.GAME.id());
    private long now;

    private DoudizhuSession restart() {
        var tag = new CompoundTag();
        table.save(tag);
        now += 60_000;
        table.load(TABLE, tag, () -> now, () -> {}, () -> {});
        var game = table.latestDoudizhu().orElseThrow();
        assertTrue(game.paused());
        return game;
    }

    private void until(DoudizhuSession game, Phase phase) {
        for (int i = 0; i < 500 && game.round().phase() != phase; i++) {
            now += game.round().remainingMillis();
            game.serverTick();
        }
        assertEquals(phase, game.round().phase());
    }

    private Optional<DoudizhuView> view(DoudizhuSession game, UUID player, boolean mounted) {
        BiPredicate<UUID, UUID> sameTeam = (actor, holder) -> NEXT.equals(actor) && A.equals(holder);
        var board = DoudizhuViews.board(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, game);
        return DoudizhuViews.project(game, board, player, mounted, false, sameTeam, sameTeam);
    }

    @Test
    public void hiddenDoubleFollowsSeatThroughPauseReplacementAndSecondDisconnect() {
        table.startDoudizhu(TABLE, MEMBERS, Map.of(A, "甲", B, "乙", C, "丙"), 12, () -> {}, () -> {});
        var first = restart();
        for (var id : List.of(A, B, C)) assertTrue(first.updatePresence(id, SEATED));
        until(first, Phase.CALL);
        for (int i = 0; i < 2 && !first.round().actions(0).contains(CALL); i++) {
            now += first.round().remainingMillis();
            first.serverTick();
            until(first, Phase.CALL);
        }
        assertTrue(first.act(A, first.round().window(), CALL, List.of()));
        until(first, Phase.DOUBLE);
        assertEquals(0, first.round().landlord().orElseThrow());
        var hand = first.round().hand(0);
        assertTrue(first.act(A, first.round().window(), DOUBLE, List.of()));
        assertTrue(first.updatePresence(A, OFFLINE));
        now += 5_000;
        first.serverTick();
        assertTrue(first.isManaged(0));
        assertTrue(first.updatePresence(B, AWAY));
        assertTrue(first.updatePresence(C, OFFLINE));
        assertTrue(first.paused());

        var game = restart();
        assertTrue(first.controls().closed());
        assertEquals(first.roundId(), game.roundId());
        assertEquals(11_000, game.round().remainingMillis());
        assertTrue(game.updatePresence(B, SEATED));
        assertTrue(game.updatePresence(C, SEATED));
        var offer = view(game, NEXT, false).orElseThrow();
        assertEquals(List.of(0), offer.replacements());
        assertTrue(offer.hand().isEmpty());
        var seat = offer.board().seats().get(0);
        assertTrue(seat.chosen());
        assertEquals(-1, seat.doubled());
        assertEquals(Optional.of(A), seat.managedPlayer());
        assertTrue(game.takeOverSeat(0, NEXT, "丁", true));
        assertFalse(game.paused());
        assertFalse(game.isManaged(0));
        assertTrue(view(game, A, true).isEmpty());
        var replacement = view(game, NEXT, true).orElseThrow();
        assertEquals(hand, replacement.hand());
        assertTrue(replacement.actions().isEmpty());
        assertFalse(game.act(NEXT, replacement.window(), DECLINE_DOUBLE, List.of()));

        // 新操作者再次下线，应从零等待 5 秒，不能继承上一位的托管或清掉已提交的加倍。
        assertTrue(game.updatePresence(NEXT, OFFLINE));
        now += 4_999;
        game.serverTick();
        assertFalse(game.isManaged(0));
        var last = restart();
        assertTrue(last.updatePresence(B, SEATED));
        assertTrue(last.updatePresence(C, SEATED));
        assertTrue(last.resume(B));
        now++;
        last.serverTick();
        assertTrue(last.isManaged(0));
        assertEquals(Optional.of(NEXT), last.operator(0));
        assertFalse(last.updatePresence(A, SEATED));
        assertTrue(last.updatePresence(NEXT, SEATED));
        assertFalse(last.isManaged(0));
        var round = last.round();
        assertTrue(last.act(B, round.window(), DECLINE_DOUBLE, List.of()));
        assertTrue(last.act(C, round.window(), DECLINE_DOUBLE, List.of()));
        assertEquals(Map.of(0, true, 1, false, 2, false), round.doubles());
        until(last, Phase.LEAD);
        var play = List.of(hand.get(0));
        assertFalse(last.act(A, round.window(), PLAY, play));
        assertTrue(last.act(NEXT, round.window(), PLAY, play));

        until(last, Phase.FINISH);
        var points = round.settlement().orElseThrow().points();
        var record = DoudizhuAccounting.freeze(last).orElseThrow();
        assertEquals(Map.of(NEXT, points.get(0), B, points.get(1), C, points.get(2)), record.results());
        var data = DoudizhuStatsData.empty();
        assertEquals(MatchLedger.Status.APPLIED, data.submit(record, last.bindings().names()));
        var reloaded = DoudizhuStatsData.load(data.save(new CompoundTag()));
        var finish = restart();
        assertEquals(MatchLedger.Status.DUPLICATE, reloaded.submit(
                DoudizhuAccounting.freeze(finish).orElseThrow(), finish.bindings().names()));
        assertEquals(3, reloaded.leaderboard().size());
        for (var entry : reloaded.leaderboard()) {
            assertEquals(1, entry.games());
            assertEquals(record.results().get(entry.player()).longValue(), entry.points());
        }
    }
}
