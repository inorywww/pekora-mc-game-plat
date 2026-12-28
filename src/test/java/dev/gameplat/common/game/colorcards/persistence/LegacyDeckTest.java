package dev.gameplat.common.game.colorcards.persistence;

import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.stats.AccountingFixture;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.SnapshotException.Reason;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.engine.Presence.SEATED;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.ACCEPT_LIGHTNING;
import static org.junit.Assert.*;

public class LegacyDeckTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private static final UUID TABLE = new UUID(1, 0);
    private static final UUID A = new UUID(1, 1);
    private static final UUID B = new UUID(1, 2);
    private long now;
    private int settlements;

    // 8e291b4 实际写出的合成局，不能用当前版本的发牌器重建。
    private CompoundTag fixture(String name) throws Exception {
        try (var stream = getClass().getResourceAsStream("/colorcards/v1/" + name + ".snbt")) {
            assertNotNull(stream);
            return TagParser.parseTag(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private TableMatchStorage load(CompoundTag match) {
        var root = new CompoundTag();
        root.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, match);
        var storage = new TableMatchStorage(ColorCards.GAME.id());
        storage.load(TABLE, root, () -> now, () -> settlements++, () -> {});
        return storage;
    }

    private static void checkDeck(ColorCardsSave save, int size, int sodas) {
        var ids = new ArrayList<>(save.stock());
        ids.addAll(save.discards());
        ids.add(save.topCard());
        save.lightningCard().ifPresent(ids::add);
        save.seats().forEach(seat -> ids.addAll(seat.hand()));
        assertEquals(size, ids.size());
        assertEquals(size, new HashSet<>(ids).size());
        assertEquals(sodas, ids.stream().filter(id -> id.startsWith("none/lightning/")).count());
    }

    @Test
    public void pausedSnapshotsRetainCardOrderSeatsAndRemainingTime() throws Exception {
        for (String name : List.of("soda-response", "last-card")) {
            var match = fixture(name);
            var original = ColorCardsNbt.read(match);
            var save = original.save();
            assertEquals(1, save.formatVersion());
            checkDeck(save, 122, 2);
            assertEquals(Map.of(8, 0, 3, 2), original.seatChairs());
            assertEquals(Map.of(A, 8, B, 3), save.seatHistory());
            assertEquals(1234, save.openDecision().orElseThrow().elapsedMillis());
            if (name.equals("soda-response")) {
                assertEquals("none/lightning/1", save.lightningCard().orElseThrow());
                assertTrue(save.lightningHit());
                assertEquals(2, save.penaltyAmount());
            } else {
                assertEquals(List.of("none/wild/1"), save.seats().get(0).hand());
            }
            for (int i = 0; i < 2; i++) {
                var session = load(match).activeSession(ColorCardsSession.class).orElseThrow();
                now += 60_000;
                assertFalse(session.tick());
                match = ColorCardsNbt.write(session);
                assertFalse(match.contains("WheelSeed"));
                assertFalse(match.contains("PendingWheel"));
                assertEquals(original, ColorCardsNbt.read(match));
            }
        }
    }

    @Test
    public void declaredVersionDeterminesDeckEvenWhenBothNewCopiesAreMissing() throws Exception {
        var tag = fixture("last-card");
        tag.putInt("FormatVersion", 2);
        assertPreserved(tag, Reason.CORRUPTED);
        var stock = tag.getList("Stock", Tag.TAG_STRING);
        stock.add(StringTag.valueOf("none/lightning/3"));
        assertPreserved(tag, Reason.CORRUPTED);
        stock.add(StringTag.valueOf("none/lightning/4"));
        var session = load(tag).activeSession(ColorCardsSession.class).orElseThrow();
        checkDeck(session.exportSave(), 124, 4);
        var rewritten = ColorCardsNbt.write(session);
        assertFalse(rewritten.contains("WheelSeed"));
        assertFalse(rewritten.contains("PendingWheel"));
        assertEquals(ColorCardsNbt.read(tag), ColorCardsNbt.read(rewritten));
        tag.putInt("FormatVersion", 1);
        assertPreserved(tag, Reason.CORRUPTED);
        tag.putInt("FormatVersion", 3);
        tag.putLong("WheelSeed", 0);
        assertPreserved(tag, Reason.CORRUPTED); // 同为 124 张，护盾不能混入转盘牌组。
        tag.putInt("FormatVersion", 2);
        assertPreserved(tag, Reason.CORRUPTED);
        tag.remove("WheelSeed");
        tag.putInt("FormatVersion", 4);
        assertPreserved(tag, Reason.CORRUPTED); // 混合局不能套用旧牌组，也不能缺少电脑阵容。
        tag.putInt("FormatVersion", 5);
        assertPreserved(tag, Reason.CORRUPTED); // 女仆局同样依赖转盘牌组和完整的阵容。
        tag.putInt("FormatVersion", 6);
        assertPreserved(tag, Reason.UNSUPPORTED_VERSION);
        tag.putInt("FormatVersion", 2);
        stock.set(0, stock.get(1));
        assertPreserved(tag, Reason.CORRUPTED);
    }

    private void assertPreserved(CompoundTag tag, Reason reason) {
        var expected = tag.copy();
        var storage = load(tag);
        assertFalse(storage.hasActiveMatch());
        assertEquals(reason, storage.corruptReason().orElseThrow());
        var saved = new CompoundTag();
        storage.save(saved);
        assertEquals(expected, saved.get(TableMatchStorage.KEY_MATCH_SNAPSHOT));
    }

    @Test
    public void resumeSodaHitAcrossRecycleKeepsLegacyDeckAndSeed() throws Exception {
        var match = fixture("soda-response");
        var stock = match.getList("Stock", Tag.TAG_STRING);
        var discards = match.getList("Discards", Tag.TAG_STRING);
        while (stock.size() > 1) discards.add(stock.remove(stock.size() - 1));
        var first = resolveHit(match);
        assertEquals(first, resolveHit(match));
        assertEquals(0, settlements);
    }

    private ColorCardsSave resolveHit(CompoundTag match) throws Exception {
        var session = load(match).activeSession(ColorCardsSession.class).orElseThrow();
        session.updatePresence(A, SEATED);
        session.updatePresence(B, SEATED);
        var decision = session.view(A).personal().orElseThrow().decision().orElseThrow();
        assertTrue(session.act(A, decision.token(), ACCEPT_LIGHTNING).accepted());
        var saved = session.exportSave();
        assertEquals(1, saved.formatVersion());
        checkDeck(saved, 122, 2);
        assertTrue(saved.stock().size() > 1);
        assertTrue(saved.lightningCard().isEmpty());
        assertEquals(2, saved.penaltyAmount());
        assertEquals("after_effect", saved.openDecision().orElseThrow().timeoutKind());
        var restored = load(ColorCardsNbt.write(session)).activeSession(ColorCardsSession.class).orElseThrow();
        assertEquals(saved, restored.exportSave());
        restored.updatePresence(A, SEATED);
        restored.updatePresence(B, SEATED);
        now += 1_999;
        assertFalse(restored.tick());
        now++;
        assertTrue(restored.tick());
        var ordinary = restored.exportSave();
        assertEquals("ordinary", ordinary.openDecision().orElseThrow().timeoutKind());
        assertEquals(15_000, restored.view(A).table().orElseThrow().remainingMillis());
        assertEquals(saved.stock(), ordinary.stock());
        assertEquals(saved.seats(), ordinary.seats());
        assertEquals(saved.lightningSeed(), ordinary.lightningSeed());
        assertEquals(saved.shuffleSeed(), ordinary.shuffleSeed());
        assertTrue(restored.drainFrame().actions().isEmpty());
        checkDeck(ordinary, 122, 2);
        return saved;
    }

    @Test
    public void bothShieldDecksSettleOnceAndReopenWithWheelsWithoutLosingScores() throws Exception {
        for (int version : List.of(1, 2)) checkRestart(version);
    }

    private void checkRestart(int version) throws Exception {
        settlements = 0;
        var savedMatch = fixture("last-card");
        if (version == 2) {
            savedMatch.putInt("FormatVersion", 2);
            var stock = savedMatch.getList("Stock", Tag.TAG_STRING);
            stock.add(StringTag.valueOf("none/lightning/3"));
            stock.add(StringTag.valueOf("none/lightning/4"));
        }
        var scores = AccountingFixture.open(temp.newFolder());
        var table = load(savedMatch);
        var session = table.activeSession(ColorCardsSession.class).orElseThrow();
        session.updatePresence(A, SEATED);
        session.updatePresence(B, SEATED);
        var token = session.view(A).personal().orElseThrow().decision().orElseThrow().token();
        var last = List.of("none/wild/1");
        assertTrue(session.play(A, token, last).accepted());
        assertFalse(session.play(A, token, last).accepted());
        assertFalse(session.tick());
        var result = session.view(null).settlement().orElseThrow();
        assertEquals(session.roundId(), result.roundId());
        assertTrue(result.entries().stream().anyMatch(e -> A.equals(e.player()) && e.outcome() == Settlement.Outcome.WIN));
        checkDeck(session.exportSave(), version == 1 ? 122 : 124, version == 1 ? 2 : 4);
        assertEquals(version, session.exportSave().formatVersion());
        scores.accounting().settle(session);
        assertEquals(1, scores.data().totals().get(A).wins());
        assertFalse(table.hasActiveMatch());
        var saved = new CompoundTag();
        table.save(saved);
        assertFalse(saved.contains(TableMatchStorage.KEY_MATCH_SNAPSHOT));

        table.start(TABLE, List.of(new Member(A, 0, 8), new Member(B, 2, 3)),
                Map.of(), 7L, () -> settlements++, () -> {});
        var next = table.activeSession(ColorCardsSession.class).orElseThrow();
        assertNotEquals(session.roundId(), next.roundId());
        assertFalse(next.play(A, token, last).accepted());
        var opened = next.exportSave();
        assertEquals(3, opened.formatVersion());
        checkDeck(opened, 124, 4);
        var all = new ArrayList<>(opened.stock());
        opened.seats().forEach(seat -> all.addAll(seat.hand()));
        assertEquals(4, all.stream().filter(id -> id.startsWith("none/wheel/")).count());
        assertFalse(all.stream().anyMatch(id -> id.startsWith("none/shield/")));
        scores.accounting().settle(session);
        assertEquals(1, scores.data().totals().get(A).games());
        assertEquals(1, scores.data().totals().get(B).losses());
        assertEquals(1, settlements);
    }
}
