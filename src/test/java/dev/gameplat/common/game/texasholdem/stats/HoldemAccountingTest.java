package dev.gameplat.common.game.texasholdem.stats;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.serialization.Dynamic;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.games.texasholdem.stats.HoldemLeaderboard.Entry;
import dev.gameplat.engine.room.GameRoom.Member;
import dev.gameplat.engine.stats.MatchRecord;
import dev.gameplat.forge.GamePlat;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.ALL_IN;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.FOLD;
import static org.junit.Assert.*;

public class HoldemAccountingTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private static final UUID A = new UUID(1, 1), B = new UUID(1, 2), ID = new UUID(2, 1);
    private static final List<Member> MEMBERS = List.of(new Member(A, 0, 42), new Member(B, 7, 11));
    private static final Map<UUID, String> NAMES = Map.of(A, "Alice", B, "Bob");
    private static final MatchRecord<Integer> FIRST = new MatchRecord<>(TexasHoldem.GAME.id(), ID,
            Map.of(A, 150, B, -150));
    private static final MatchRecord<Integer> OTHER = new MatchRecord<>(TexasHoldem.GAME.id(), ID,
            Map.of(A, -150, B, 150));
    private static final String MAIN = HoldemStatsData.FILE + ".dat";
    private static final String PENDING = HoldemStatsData.FILE + "_pending.dat";

    private static final DataFixer SAME_VERSION = new DataFixer() {
        @Override
        public <T> Dynamic<T> update(DSL.TypeReference type, Dynamic<T> data, int from, int to) {
            assertEquals(from, to);
            return data;
        }

        @Override
        public Schema getSchema(int version) {
            throw new UnsupportedOperationException();
        }
    };

    @BeforeClass
    public static void version() {
        SharedConstants.tryDetectVersion();
    }

    private static HoldemAccounting open(Path dir) {
        return new HoldemAccounting(new DimensionDataStorage(dir.toFile(), SAME_VERSION), dir);
    }

    @Test
    public void managedAndOfflineOriginalSeatsCountOnceAtFinalPayoutEvenAtZero() throws Exception {
        for (boolean managed : List.of(true, false)) {
            var dir = temp.newFolder().toPath();
            var accounting = open(dir);
            var clock = new AtomicLong();
            var session = HoldemSession.start(UUID.randomUUID(), MEMBERS, NAMES, ComputerRoster.EMPTY, 4096,
                    clock::get, () -> {}, () -> {});
            session.whenResultReady(accounting::settle);
            if (managed) assertTrue(session.updatePresence(A, Presence.OFFLINE));
            for (int hand = 1; hand <= 4; hand++) {
                clock.addAndGet(4_200);
                assertTrue(session.serverTick());
                int seat = session.match().actor().orElseThrow();
                if (managed && seat == 42) {
                    clock.addAndGet(5_000);
                    assertTrue(session.serverTick());
                    assertTrue(session.isManaged(seat));
                } else {
                    if (!managed && hand == 4) assertTrue(session.updatePresence(A, Presence.OFFLINE));
                    assertTrue(session.submit(seat == 42 ? A : B, session.token(), FOLD, 0));
                }
                if (hand == 4) break;
                assertFalse(accounting.recorded(session.roundId()));
                assertTrue(accounting.leaderboard().isEmpty());
                clock.addAndGet(session.match().resultRemainingMillis());
                assertTrue(session.serverTick());
            }
            assertFalse(session.match().finished());
            assertEquals(Presence.OFFLINE, session.presence(42).orElseThrow());
            assertEquals(Map.of(A, 0, B, 0), HoldemAccounting.freeze(session).orElseThrow().results());
            assertTrue(open(dir).recorded(session.roundId()));
            open(dir).settle(session);
            assertEquals(List.of(new Entry(1, A, "Alice", 1, 0), new Entry(1, B, "Bob", 1, 0)),
                    open(dir).leaderboard());
        }
    }

    @Test
    public void allInBeforeDisconnectStillCreditsTheOriginalPlayerOnEachOfTwoTables() throws Exception {
        var dir = temp.newFolder().toPath();
        var accounting = open(dir);
        // 开局种子只控制首庄。固定两桌牌序，让庄家 A 用黑桃 A 赢过公共牌同花。
        var deck = new ArrayList<>(HoldemCard.deck());
        Collections.swap(deck, 1, deck.indexOf(HoldemCard.fromId("spades_a")));
        var stakes = Map.of(42, new Stake(1000, 10, 10, false, false), 11, new Stake(1000, 20, 20, false, false));
        var round = new HoldemSnapshot.Round(0, 11, 42, 20, stakes);
        var state = new HoldemSnapshot(1, 42, deck, round, 0, HoldemSnapshot.Phase.DECISION, 20_000);
        for (int table = 1; table <= 2; table++) {
            var clock = new AtomicLong();
            var session = HoldemSession.restore(UUID.randomUUID(), UUID.randomUUID(), MEMBERS, NAMES,
                    state, false, clock::get, () -> {}, () -> {});
            session.whenResultReady(accounting::settle);
            assertTrue(session.updatePresence(A, Presence.SEATED));
            assertTrue(session.updatePresence(B, Presence.SEATED));
            assertTrue(session.submit(A, session.token(), ALL_IN, 1_000));
            assertTrue(session.updatePresence(A, Presence.OFFLINE));
            clock.addAndGet(5_000);
            assertTrue(session.serverTick());
            assertTrue(session.isManaged(42));
            assertTrue(session.submit(B, session.token(), ALL_IN, 1_000));
            assertFalse(accounting.recorded(session.roundId()));
            for (int step = 0; step < 5 && session.match().finalScore().isEmpty(); step++) {
                clock.addAndGet(session.motion().displayMillis(session.match().boardSize()));
                assertTrue(session.serverTick());
            }
            assertEquals(Map.of(42, 1_000, 11, -1_000), session.match().finalScore().orElseThrow().net());
            assertTrue(open(dir).recorded(session.roundId()));
            assertEquals(List.of(new Entry(1, A, "Alice", table, 1_000L * table),
                    new Entry(2, B, "Bob", table, -1_000L * table)), open(dir).leaderboard());
        }
    }

    @Test
    public void clearingAnIncompleteMatchOrFinishingMixedMatchesProducesNoFiles() throws Exception {
        var dir = temp.newFolder().toPath();
        var accounting = open(dir);
        var table = new TableMatchStorage(TexasHoldem.GAME.id());
        var unfinished = (HoldemSession) table.start(UUID.randomUUID(), MEMBERS, NAMES, 0, () -> {}, () -> {});
        unfinished.whenResultReady(accounting::settle);
        table.clear();
        accounting.settle(unfinished);
        assertFalse(accounting.recorded(unfinished.roundId()));
        for (boolean replace : List.of(false, true)) {
            var clock = new AtomicLong();
            var mixed = HoldemSession.start(UUID.randomUUID(), MEMBERS, NAMES,
                    new ComputerRoster(Map.of(), Map.of(11, B)), 4096, clock::get, () -> {}, () -> {});
            mixed.whenResultReady(accounting::settle);
            if (replace) assertTrue(mixed.replaceMaid(11, ComputerAppearance.CAT));
            // 直接由服务端超时推进。即使一方已替换为普通电脑，仍是混合开局。
            for (int step = 0; step < 16 && mixed.match().finalScore().isEmpty(); step++) {
                clock.addAndGet(45_000);
                assertTrue(mixed.tick());
            }
            assertTrue(mixed.match().finalScore().isPresent());
            assertTrue(HoldemAccounting.freeze(mixed).isEmpty());
            assertFalse(accounting.recorded(mixed.roundId()));
        }
        assertTrue(accounting.leaderboard().isEmpty());
        assertFalse(Files.exists(dir.resolve(MAIN)));
        assertFalse(Files.exists(dir.resolve(PENDING)));
    }

    @Test
    public void isolatedWorldsAndGamesAggregateDistinctRoundsOnce() throws Exception {
        var dir = temp.newFolder().toPath();
        var previous = new byte[]{4, 6, 8};
        var foreign = List.of(ColorCards.GAME, Doudizhu.GAME).stream()
                .map(game -> dir.resolve(GamePlat.MOD_ID + "_" + game.id().value() + "_stats.dat")).toList();
        for (var file : foreign) Files.write(file, previous);
        open(dir).submit(FIRST, NAMES);
        var again = open(dir);
        again.submit(FIRST, Map.of(A, "Old"));
        again.submit(OTHER, NAMES);
        assertFalse(Files.exists(dir.resolve(PENDING)));
        var second = new MatchRecord<>(TexasHoldem.GAME.id(), UUID.randomUUID(), Map.of(A, -500, B, 500));
        again.submit(second, NAMES);
        assertEquals(List.of(new Entry(1, B, "Bob", 2, 350), new Entry(2, A, "Alice", 2, -350)),
                open(dir).leaderboard());
        assertTrue(open(dir).recorded(ID));
        assertTrue(open(dir).recorded(second.settlementId()));
        for (var file : foreign) assertArrayEquals(previous, Files.readAllBytes(file));
        var otherWorld = open(temp.newFolder().toPath());
        assertFalse(otherWorld.recorded(ID));
        otherWorld.submit(OTHER, NAMES);
        assertEquals(new Entry(1, B, "Bob", 1, 150), otherWorld.leaderboard().get(0));
    }

    @Test
    public void failedWriteQueuesOriginalAndBlocksAnEarlierTableBeforeStartupRetry() throws Exception {
        var dir = temp.newFolder().toPath();
        var file = dir.resolve(MAIN);
        var pending = dir.resolve(PENDING);
        var storage = new DimensionDataStorage(dir.toFile(), SAME_VERSION);
        var data = HoldemStatsData.get(storage, dir);
        Files.createDirectory(file);
        new HoldemAccounting(storage, dir).submit(FIRST, NAMES);
        assertTrue(data.isDirty());
        assertTrue(Files.isDirectory(file));
        byte[] backup = Files.readAllBytes(pending);
        Files.move(file, dir.resolve("simulated-failure"));
        var next = open(dir);
        assertTrue(next.recorded(ID));
        assertTrue(next.leaderboard().isEmpty());
        next.submit(OTHER, NAMES);
        next.submit(FIRST, Map.of(A, "Old"));
        assertArrayEquals(backup, Files.readAllBytes(pending));
        next.retryPending();
        assertFalse(Files.exists(pending));
        assertEquals(data.leaderboard(), open(dir).leaderboard());
        // 主账已保存、待补文件尚未移除就中断。
        Files.write(pending, backup);
        open(dir).retryPending();
        assertFalse(Files.exists(pending));
        assertEquals(data.leaderboard(), open(dir).leaderboard());
    }

    @Test
    public void damagedFilesCannotBeMistakenForAnUnsettledRoundOrOverwritten() throws Exception {
        var dir = temp.newFolder().toPath();
        byte[] invalid = {1, 2, 3};
        Files.write(dir.resolve(MAIN), invalid);
        var accounting = open(dir);
        assertThrows(IllegalStateException.class, () -> accounting.recorded(ID));
        accounting.submit(FIRST, NAMES);
        assertTrue(accounting.recorded(ID));
        assertThrows(IllegalStateException.class, () -> accounting.recorded(UUID.randomUUID()));
        accounting.retryPending();
        assertArrayEquals(invalid, Files.readAllBytes(dir.resolve(MAIN)));
        var other = temp.newFolder().toPath();
        Files.write(other.resolve(PENDING), invalid);
        assertThrows(IllegalStateException.class, () -> open(other).recorded(ID));
        open(other).submit(FIRST, NAMES);
        assertEquals(new Entry(1, A, "Alice", 1, 150), open(other).leaderboard().get(0));
        open(other).retryPending();
        assertArrayEquals(invalid, Files.readAllBytes(other.resolve(PENDING)));
    }

    @Test
    public void permanentDataContainsNoCardsOrHandHistoryAndRequiresConsistentTotals() throws Exception {
        var dir = temp.newFolder().toPath();
        open(dir).submit(FIRST, NAMES);
        var root = NbtIo.readCompressed(dir.resolve(MAIN).toFile()).getCompound("data");
        assertEquals(Set.of("Version", "Game", "Players", "Rounds"), root.getAllKeys());
        var player = root.getCompound("Players").getCompound(A.toString());
        assertEquals(Set.of("Games", "Net", "Name"), player.getAllKeys());
        var round = root.getCompound("Rounds").getCompound(ID.toString());
        assertEquals(Set.of(A.toString(), B.toString()), round.getAllKeys());
        assertEquals(150, round.getInt(A.toString()));
        root.putInt("Version", 2);
        assertThrows(IllegalArgumentException.class, () -> HoldemStatsData.load(root));
        root.putInt("Version", 1);
        root.putString("Game", Doudizhu.GAME.id().value());
        assertThrows(IllegalArgumentException.class, () -> HoldemStatsData.load(root));
        root.putString("Game", FIRST.gameId().value());
        player.putLong("Net", 149);
        assertThrows(IllegalArgumentException.class, () -> HoldemStatsData.load(root));
        round.putInt(A.toString(), 149);
        assertThrows(IllegalArgumentException.class, () -> HoldemStatsData.load(root));
        round.putLong(A.toString(), 150);
        assertThrows(IllegalArgumentException.class, () -> HoldemStatsData.load(root));
    }
}
