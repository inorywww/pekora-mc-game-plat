package dev.gameplat.common.game.doudizhu.persistence;

import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;
import dev.gameplat.engine.games.colorcards.save.SnapshotException.Reason;
import dev.gameplat.engine.games.doudizhu.round.Action;
import dev.gameplat.engine.games.doudizhu.round.Phase;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.Assert.*;

public class DoudizhuNbtTest {
    private final UUID table = UUID.randomUUID();
    private final List<Member> members = List.of(new Member(UUID.randomUUID(), 3, 9),
            new Member(UUID.randomUUID(), 1, 0), new Member(UUID.randomUUID(), 0, 5));

    private DoudizhuSession start(long seed) {
        return DoudizhuSession.start(table, members, Map.of(), seed, () -> {}, () -> {});
    }

    private DoudizhuSession restore(DoudizhuSession source) throws SnapshotException {
        var raw = DoudizhuNbt.write(source);
        var restored = DoudizhuNbt.read(table, raw.copy(), () -> fail("settled during load"), () -> {});
        assertEquals(raw, DoudizhuNbt.write(restored));
        assertEquals(source.roundId(), restored.roundId());
        assertEquals(source.bindings(), restored.bindings());
        assertNotEquals(source.manageRevision(), restored.manageRevision());
        assertNotEquals(source.round().window(), restored.round().window());
        assertEquals(source.round().snapshot(), restored.round().snapshot());
        assertEquals(source.round().doubles(), restored.round().doubles());
        assertEquals(source.round().candidate(), restored.round().candidate());
        assertEquals(source.round().bidMultiplier(), restored.round().bidMultiplier());
        assertEquals(source.round().target(), restored.round().target());
        assertEquals(source.round().landlord(), restored.round().landlord());
        assertEquals(source.isActive(), restored.paused());
        for (var member : members) {
            int seat = member.seatId();
            assertEquals(source.round().actions(seat), restored.round().actions(seat));
            assertEquals(Presence.OFFLINE, restored.presence(seat).orElseThrow());
        }
        source.round().settlement().ifPresent(result ->
                assertEquals(result.points(), restored.round().settlement().orElseThrow().points()));
        return restored;
    }

    @Test
    public void resumesEveryPhaseWithSameRemainingTimeAndAllPrivateState() throws Exception {
        var visited = EnumSet.noneOf(Phase.class);
        // 首局正常叫抢，其后两次无人叫。种子 2 强制地主首出大王，两名农民都没有炸弹。
        for (int seed : List.of(0, 1, 2)) {
            var game = start(seed);
            for (int step = 0; step < 500; step++) {
                var phase = game.round().phase();
                visited.add(phase);
                game.round().advance(game.round().remainingMillis() / 2);
                game = restore(game);
                var round = game.round();
                if (phase == Phase.SETTLED) break;
                if (phase == Phase.LEAD) assertTrue(round.moves().isEmpty());
                if (phase == Phase.FINISH) assertFalse(round.moves().isEmpty());
                if (phase == Phase.LEAD || seed == 0 && (phase == Phase.CALL || phase == Phase.ROB)) {
                    int actor = members.stream().mapToInt(Member::seatId).filter(id -> !round.actions(id).isEmpty())
                            .findFirst().orElseThrow();
                    if (phase == Phase.LEAD) {
                        assertTrue(round.play(actor, round.window(), List.of(round.hand(actor).get(0))));
                    } else {
                        assertTrue(round.act(actor, round.window(), phase == Phase.CALL ? Action.CALL : Action.ROB));
                    }
                } else {
                    round.advance(round.remainingMillis());
                }
            }
            assertEquals(Phase.SETTLED, game.round().phase());
            assertEquals(seed != 0, game.round().forced());
            assertEquals(seed == 0 ? 1 : 2, game.round().dealNumber());
        }
        assertEquals(EnumSet.allOf(Phase.class), visited);
    }

    @Test
    public void legacyRevealResumesWithoutExtraTimeOrDealingTheBottomTwice() throws Exception {
        var game = start(5);
        var round = game.round();
        round.advance(1_500);
        int caller = members.stream().mapToInt(Member::seatId).filter(id -> !round.actions(id).isEmpty())
                .findFirst().orElseThrow();
        assertTrue(round.act(caller, round.window(), Action.CALL));
        while (round.phase() != Phase.REVEAL) round.advance(round.remainingMillis());

        var saved = DoudizhuNbt.write(game);
        assertEquals(3_000, saved.getLong("RemainingMs"));
        corrupt(saved, tag -> tag.putLong("RemainingMs", 3_001));
        for (long remaining : List.of(1L, 1_235L, 2_000L, 3_000L)) {
            var tag = saved.copy();
            tag.putLong("RemainingMs", remaining);
            var loaded = DoudizhuNbt.read(table, tag, () -> fail("settled during load"), () -> {});
            assertTrue(loaded.paused());
            for (var member : members) assertTrue(loaded.updatePresence(member.playerId(), Presence.SEATED));
            assertFalse(loaded.paused());
            var resumed = loaded.round();
            assertEquals(remaining, resumed.remainingMillis());
            resumed.advance(remaining - 1);
            assertEquals(Phase.REVEAL, resumed.phase());
            resumed.advance(1);
            assertEquals(Phase.DOUBLE, resumed.phase());
            assertEquals(16_000, resumed.remainingMillis());
            assertEquals(20, resumed.hand(caller).size());
            assertEquals(round.hand(caller), resumed.hand(caller));
            assertEquals(round.bottom(), resumed.bottom());
        }
    }

    @Test
    public void partiallyChosenDoublesStaySecretAndCannotBeChangedByReplacement() throws Exception {
        var game = start(5);
        var round = game.round();
        round.advance(1_500);
        int caller = members.stream().mapToInt(Member::seatId).filter(id -> !round.actions(id).isEmpty())
                .findFirst().orElseThrow();
        assertTrue(round.act(caller, round.window(), Action.CALL));
        while (round.phase() != Phase.DOUBLE) round.advance(round.remainingMillis());
        assertTrue(round.act(9, round.window(), Action.DOUBLE));
        assertTrue(round.act(0, round.window(), Action.DECLINE_DOUBLE));
        round.advance(1_900);

        var restored = restore(game);
        var substitute = UUID.randomUUID();
        assertTrue(restored.takeOverSeat(9, substitute, "Sub", true));
        assertEquals(Set.of(9, 0), restored.round().chosenSeats());
        assertTrue(restored.round().doubles().isEmpty());
        assertEquals(14_100, restored.round().remainingMillis());
        assertTrue(restored.updatePresence(members.get(1).playerId(), Presence.SEATED));
        assertTrue(restored.paused());
        assertTrue(restored.updatePresence(members.get(2).playerId(), Presence.SEATED));
        assertFalse(restored.paused());
        long window = restored.round().window();
        assertFalse(restored.act(substitute, window, Action.DECLINE_DOUBLE, List.of()));
        assertFalse(restored.act(members.get(0).playerId(), window, Action.DECLINE_DOUBLE, List.of()));
        assertTrue(restored.act(members.get(2).playerId(), window, Action.DOUBLE, List.of()));
        assertEquals(Map.of(9, true, 0, false, 5, true), restored.round().doubles());
    }

    @Test
    public void rejectsUnknownVersionOrCorruptIdentityCardsAndSeatFields() {
        var raw = DoudizhuNbt.write(start(4));
        var newer = raw.copy();
        newer.putInt("FormatVersion", 500);
        assertEquals(Reason.UNSUPPORTED_VERSION, failure(newer));
        corrupt(raw, tag -> tag.putString("GameId", "color_cards"));
        corrupt(raw, tag -> tag.putUUID("TableId", UUID.randomUUID()));
        corrupt(raw, tag -> tag.remove("RoundId"));
        corrupt(raw, tag -> tag.putString("Phase", "PLAY"));
        corrupt(raw, tag -> tag.putString("Phase", "FOLLOW"));
        corrupt(raw, tag -> tag.putInt("DealNumber", 3));
        corrupt(raw, tag -> tag.putLong("RemainingMs", 1_501));
        corrupt(raw, tag -> tag.putInt("RemainingMs", 1));
        corrupt(raw, tag -> tag.putInt("OpeningSeat", 50));
        corrupt(raw, tag -> tag.remove("SeatHistory"));
        corrupt(raw, tag -> tag.getList("SeatHistory", Tag.TAG_COMPOUND).getCompound(0).putString("Name", "a".repeat(65)));
        corrupt(raw, tag -> tag.getList("SeatHistory", Tag.TAG_COMPOUND).getCompound(0).putInt("Seat", 8));
        corrupt(raw, tag -> firstSeat(tag).putInt("Chair", 4));
        corrupt(raw, tag -> firstSeat(tag).remove("Operator"));
        corrupt(raw, tag -> firstSeat(tag).putInt("Choice", 1));
        corrupt(raw, tag -> firstSeat(tag).getList("Hand", Tag.TAG_STRING).remove(0));
        corrupt(raw, tag -> tag.getList("Bottom", Tag.TAG_STRING).set(0, StringTag.valueOf("bad_card")));
        corrupt(raw, tag -> tag.getList("Bottom", Tag.TAG_STRING).set(0,
                firstSeat(tag).getList("Hand", Tag.TAG_STRING).get(0)));
        corrupt(raw, tag -> tag.put("Bids", tag.get("Bottom")));
    }

    @Test
    public void rejectsInconsistentBiddingAndTurnFields() {
        var session = start(6);
        var round = session.round();
        while (round.phase() != Phase.LEAD) round.advance(round.remainingMillis());
        int leader = round.leader().orElseThrow();
        assertTrue(round.play(leader, round.window(), List.of(round.hand(leader).get(0))));
        var raw = DoudizhuNbt.write(session);
        corrupt(raw, tag -> tag.getList("Bids", Tag.TAG_COMPOUND).getCompound(0).putString("Action", "ROB"));
        corrupt(raw, tag -> tag.getCompound("Turn").putInt("Actor", leader));
        corrupt(raw, tag -> tag.getCompound("Turn").putBoolean("Rocket", true));
        corrupt(raw, tag -> tag.getCompound("Turn").putInt("Bombs", 1));
        corrupt(raw, tag -> tag.getCompound("Turn").remove("LastMove"));
        corrupt(raw, tag -> tag.getCompound("Turn").getList("Target", Tag.TAG_STRING).clear());
        corrupt(raw, tag -> tag.getCompound("Turn").getList("PlayCounts", Tag.TAG_COMPOUND)
                .getCompound(0).putInt("Count", 20));
    }

    private static CompoundTag firstSeat(CompoundTag tag) {
        return tag.getList("Seats", Tag.TAG_COMPOUND).getCompound(0);
    }

    private void corrupt(CompoundTag original, Consumer<CompoundTag> change) {
        var tag = original.copy();
        change.accept(tag);
        assertEquals(Reason.CORRUPTED, failure(tag));
    }

    private Reason failure(CompoundTag tag) {
        return assertThrows(SnapshotException.class,
                () -> DoudizhuNbt.read(table, tag, () -> {}, () -> {})).reason();
    }
}
