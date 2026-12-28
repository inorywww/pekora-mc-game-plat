package dev.gameplat.common.game.colorcards.stats;

import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.MatchPermissions;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.stats.MatchLedger;
import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static dev.gameplat.engine.Presence.*;
import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.*;
import static org.junit.Assert.*;

public class ColorCardsHandoffTest {
    private static final UUID NEXT = new UUID(20, 4);
    private static final List<String> WINNING_HAND = List.of("green/1/1", "green/2/1", "green/3/1");
    private final TableMatchStorage table = new TableMatchStorage(ColorCards.GAME.id());
    private long now;

    private ColorCardsSession restore(CompoundTag tag) {
        table.load(TABLE, tag, () -> now, () -> {}, () -> {});
        var game = table.activeSession(ColorCardsSession.class).orElseThrow();
        assertTrue(game.paused());
        assertEquals(ROUND, game.roundId());
        return game;
    }

    @Test
    public void pausedManagedTurnSurvivesFailedMountAndRestartsWithOnlyTheReplacementAuthorized() throws Exception {
        var tag = new CompoundTag();
        tag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(start(3, 0, 1, () -> now, 3, 40)));
        var first = restore(tag);
        for (var id : List.of(A, B, C)) assertTrue(first.updatePresence(id, SEATED));
        var hand = first.view(B).personal().orElseThrow().hand();
        assertTrue(first.updatePresence(B, OFFLINE));
        now += 5_000;
        first.serverTick();
        assertTrue(first.isManaged(13));
        var opening = first.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(first.play(A, opening, List.of("red/1/1")).accepted());

        // 托管只差 1 毫秒就会打完手牌，全部真人离席后，停服时间不能跨过出牌点。
        now += 2_999;
        assertTrue(first.updatePresence(A, AWAY));
        assertTrue(first.updatePresence(C, OFFLINE));
        assertTrue(first.paused());
        var paused = new CompoundTag();
        table.save(paused);
        now += 60_000;
        var game = restore(paused);
        assertTrue(first.controls().closed());
        assertTrue(game.updatePresence(A, SEATED));
        assertTrue(game.updatePresence(C, SEATED));
        assertTrue(game.isManaged(13));
        assertFalse(game.serverTick());

        // 模拟挂载过程中队伍权限被撤销。不得转交私牌、撤销托管或恢复计时。
        var allowed = new AtomicBoolean(true);
        var rolledBack = new AtomicBoolean();
        assertFalse(MatchPermissions.tryTakeOver(game, 13, NEXT, "丁", (actor, holder) -> allowed.get(),
                () -> allowed.getAndSet(false), () -> rolledBack.set(true)));
        assertTrue(rolledBack.get());
        assertTrue(game.paused());
        assertTrue(game.isManaged(13));
        assertTrue(game.view(NEXT).personal().isEmpty());
        assertTrue(MatchPermissions.tryTakeOver(game, 13, NEXT, "丁",
                (actor, holder) -> NEXT.equals(actor) && B.equals(holder), () -> true, () -> fail("Unexpected rollback")));
        assertFalse(game.paused());
        assertFalse(game.isManaged(13));
        now++;
        assertFalse(game.serverTick());
        assertEquals(3_000, game.exportSave().openDecision().orElseThrow().elapsedMillis());
        var beforeReload = game.view(NEXT).personal().orElseThrow().decision().orElseThrow().token();

        var transferred = new CompoundTag();
        table.save(transferred);
        var last = restore(transferred);
        assertFalse(last.updatePresence(B, SEATED));
        for (var id : List.of(A, C, NEXT)) assertTrue(last.updatePresence(id, SEATED));
        assertFalse(last.paused());
        assertTrue(last.view(B).personal().isEmpty());
        var personal = last.view(NEXT).personal().orElseThrow();
        assertEquals(hand, personal.hand());
        var token = personal.decision().orElseThrow().token();
        assertFalse(last.play(NEXT, beforeReload, WINNING_HAND).accepted());
        assertFalse(last.play(B, token, WINNING_HAND).accepted());
        assertTrue(last.play(NEXT, token, WINNING_HAND).accepted());
        var record = last.view(null).settlement().orElseThrow().toMatchRecord();
        assertEquals(Map.of(A, LOSS, C, LOSS, NEXT, WIN), record.results());
        var data = ColorCardsStatsData.empty();
        assertEquals(MatchLedger.Status.APPLIED, data.submit(record, last.playerNames()));
        var reloaded = ColorCardsStatsData.load(data.save(new CompoundTag()));
        assertEquals(MatchLedger.Status.DUPLICATE, reloaded.submit(record, last.playerNames()));
        assertFalse(reloaded.totals().containsKey(B));
        assertEquals(1, reloaded.leaderboard(NEXT, 3).personal().wins());
    }
}
