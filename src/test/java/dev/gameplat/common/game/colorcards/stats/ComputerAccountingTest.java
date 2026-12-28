package dev.gameplat.common.game.colorcards.stats;

import dev.gameplat.common.game.colorcards.persistence.ColorCardsNbt;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.MatchPermissions;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.room.GameRoom.Member;
import dev.gameplat.engine.stats.MatchLedger;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.common.game.colorcards.session.WheelSessionFixture.*;
import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.*;
import static org.junit.Assert.*;

public class ComputerAccountingTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private long now;

    private enum Lineup { MANAGED, REPLACED, VACANT, MIXED }

    @Test
    public void maidWinBeforeOrAfterReplacementDoesNotPostToTheOwnerOrAnySeat() throws Exception {
        SharedConstants.tryDetectVersion();
        for (boolean replace : List.of(false, true)) {
            var dir = temp.newFolder();
            var fixture = AccountingFixture.open(dir);
            var table = new TableMatchStorage(ColorCards.GAME.id());
            var source = start(3, 0, 1, () -> now, 3, 40);
            var roster = new ComputerRoster(Map.of(), Map.of(13, B));
            var first = ColorCardsSession.restore(TABLE, source.exportSave(), source.seatChairs(),
                    source.playerNames(), 0, null, roster, () -> now, () -> {}, () -> {});
            var tag = new CompoundTag();
            tag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(first));
            table.load(TABLE, tag, () -> now, () -> fixture.accounting().settle(table.latestSession(ColorCardsSession.class).orElseThrow()), () -> {});
            var game = table.activeSession(ColorCardsSession.class).orElseThrow();
            assertTrue(game.updatePresence(A, Presence.SEATED));
            assertTrue(game.updatePresence(C, Presence.SEATED));
            if (replace) assertTrue(game.resumeWithMaidReplacement(A));
            else assertTrue(game.updateComputerPresence(13, true));
            var token = game.view(A).personal().orElseThrow().decision().orElseThrow().token();
            assertTrue(game.play(A, token, List.of("red/1/1")).accepted());
            now += 3_000;
            assertTrue(game.serverTick());
            assertEquals(13, game.exportSave().winner().orElseThrow());
            assertEquals(3, game.view(null).settlement().orElseThrow().entries().size());
            fixture.accounting().settle(game);
            assertTrue(fixture.data().recorded().isEmpty());
            assertTrue(fixture.data().totals().isEmpty());
            assertTrue(fixture.data().names().isEmpty());
        }
    }

    @Test
    public void finalBindingDeterminesScoreAfterDisconnectAndLedgerReload() throws Exception {
        SharedConstants.tryDetectVersion();
        for (var lineup : Lineup.values()) {
            var directory = temp.newFolder();
            var fixture = AccountingFixture.open(directory);
            var table = new TableMatchStorage(ColorCards.GAME.id());
            Runnable finished = () -> fixture.accounting().settle(table.latestSession(ColorCardsSession.class).orElseThrow());
            var roster = lineup == Lineup.MIXED ? new ComputerRoster(Map.of(60, ComputerAppearance.CAT))
                    : ComputerRoster.EMPTY;
            // A 出红 1 后，B 可连出绿 1、2、3 收尾。C 分别保留真人、让座或作为开局电脑。
            var source = start(3, 0, 1, () -> now, 3, 40);
            var initial = ColorCardsSession.restore(TABLE, source.exportSave(), source.seatChairs(),
                    source.playerNames(), 0, null, roster, () -> now, finished, () -> {});
            var tag = new CompoundTag();
            tag.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, ColorCardsNbt.write(initial));
            table.load(TABLE, tag, () -> now, finished, () -> {});
            var session = table.activeSession(ColorCardsSession.class).orElseThrow();
            assertTrue(session.updatePresence(A, Presence.SEATED));
            if (roster.ranked()) assertTrue(session.updatePresence(C, Presence.SEATED));
            assertTrue(session.updatePresence(B, Presence.SEATED));
            if (lineup == Lineup.VACANT) assertTrue(session.yieldSeat(C));
            assertTrue(session.updatePresence(B, Presence.OFFLINE));
            now += 5000;
            assertTrue(session.serverTick());
            assertTrue(session.isManaged(13));
            var winner = B;
            if (lineup == Lineup.REPLACED) {
                winner = UUID.randomUUID();
                assertTrue(MatchPermissions.tryTakeOver(session, 13, winner, "Next",
                        (candidate, holder) -> holder.equals(B), () -> true, () -> fail("Unexpected dismount")));
            }
            var first = session.view(A).personal().orElseThrow().decision().orElseThrow().token();
            assertTrue(session.play(A, first, List.of("red/1/1")).accepted());
            if (lineup == Lineup.REPLACED) {
                var last = session.view(winner).personal().orElseThrow().decision().orElseThrow().token();
                assertTrue(session.play(winner, last, List.of("green/1/1", "green/2/1", "green/3/1")).accepted());
            } else {
                now += 3000;
                assertTrue(session.serverTick());
            }
            assertTrue(session.isSettled());
            assertFalse(session.serverTick());
            fixture.accounting().settle(session);
            var record = session.view(null).settlement().orElseThrow().toMatchRecord();
            var data = fixture.data();
            var file = directory.toPath().resolve(ColorCardsStatsData.FILE + ".dat").toFile();
            data.save(file);
            if (!roster.ranked()) {
                assertTrue(data.recorded().isEmpty());
                assertTrue(data.totals().isEmpty());
                assertFalse(file.exists());
                continue;
            }
            var expected = lineup == Lineup.VACANT ? Map.of(A, LOSS, winner, WIN) : Map.of(A, LOSS, winner, WIN, C, LOSS);
            assertEquals(Map.of(session.roundId(), expected), data.recorded());
            assertEquals(expected.keySet(), data.names().keySet());
            var restored = ColorCardsStatsData.load(NbtIo.readCompressed(file).getCompound("data"));
            assertEquals(MatchLedger.Status.DUPLICATE, restored.submit(record, session.playerNames()));
            assertEquals(data.recorded(), restored.recorded());
            assertEquals(data.totals(), restored.totals());
            assertEquals(1, restored.totals().get(winner).wins());
        }
    }

    @Test
    public void restoredMixedGamesShowResultsAndHumanRematchAloneScoresOnce() throws Exception {
        var fixture = AccountingFixture.open(temp.newFolder());
        var accounting = fixture.accounting();
        var data = fixture.data();
        var tableId = UUID.randomUUID();
        var table = new TableMatchStorage(ColorCards.GAME.id());
        var host = UUID.randomUUID();
        var guest = UUID.randomUUID();
        var mixed = new ComputerRoster(Map.of(4, ComputerAppearance.CAT));
        Runnable finished = () -> accounting.settle(table.latestSession(ColorCardsSession.class).orElseThrow());
        for (var roster : List.of(mixed, ComputerRoster.EMPTY, mixed)) {
            var other = roster.ranked() ? guest : UUID.randomUUID();
            var members = List.of(new Member(host, 3, 1), new Member(other, 0, 4));
            var session = table.start(tableId, members, Map.of(host, "Alice", other, "Bob"),
                    roster, 93L, finished, () -> {});
            var saved = new CompoundTag();
            table.save(saved);
            table.load(tableId, saved, () -> now, finished, () -> {});
            var restored = table.activeSession(ColorCardsSession.class).orElseThrow();
            assertEquals(session.roundId(), restored.roundId());
            assertEquals(roster, restored.computers());
            assertTrue(restored.updatePresence(host, Presence.SEATED));
            if (roster.ranked()) assertTrue(restored.updatePresence(other, Presence.SEATED));
            // 模拟操作来源变化，开局为真人的席位仍按真人计分。
            for (var member : members) {
                if (!roster.isComputer(member.seatId())) {
                    assertTrue(restored.assignComputer(member.seatId(), SeatControl.computer(member.playerId()),
                            SeatControl.ComputerRole.REGULAR, member.seatId()));
                }
            }
            int count = data.recorded().size();
            for (int i = 0; i < 2000 && restored.isActive(); i++) {
                now += 3000;
                restored.serverTick();
            }
            assertEquals(2, restored.view(null).settlement().orElseThrow().entries().size());
            accounting.settle(restored);
            assertEquals(count + (roster.ranked() ? 1 : 0), data.recorded().size());
            assertEquals(roster.ranked(), data.names().containsKey(other));
        }
        assertEquals(1, data.totals().get(host).games());
        assertEquals(1, data.totals().get(guest).games());
    }
}
