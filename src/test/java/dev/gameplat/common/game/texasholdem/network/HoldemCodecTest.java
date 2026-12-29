package dev.gameplat.common.game.texasholdem.network;

import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.games.texasholdem.BestFive;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import dev.gameplat.engine.games.texasholdem.betting.BetOptions;
import dev.gameplat.engine.games.texasholdem.settlement.MatchScore;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.Assert.*;

public class HoldemCodecTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final BlockPos CENTER = new BlockPos(-12, 64, 24);
    private static final UUID TABLE = new UUID(1, 2), ROUND = new UUID(3, 4);
    private static final List<HoldemCard> FIRST = HoldemCard.deck().subList(0, 2);
    private static final List<HoldemCard> SECOND = HoldemCard.deck().subList(13, 15);
    private static final List<HoldemCard> THIRD = HoldemCard.deck().subList(26, 28);
    private static final List<HoldemCard> BOARD = HoldemCard.deck().subList(8, 13);
    private static final Map<Integer, String> NAMES = Map.of(13, "甲", 29, "乙", 77, "丙");
    private static final List<HoldemView.Seat> SEATS = List.of(
            new HoldemView.Seat(13, 2, 1_010, 100, 0, false),
            new HoldemView.Seat(29, 5, 1_010, 100, 0, false),
            new HoldemView.Seat(77, 7, 980, 20, 0, true));
    private final FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

    @After
    public void release() { buf.release(); }

    private HoldemState state(int self, boolean personal, HoldemView view) {
        return new HoldemState(WORLD, CENTER, TABLE, ROUND, view, NAMES, self, -1, 0, false,
                false, personal, personal ? 982 : 0, 0, Optional.empty(), personal,
                new HoldemMotion(false, Math.min(4, view.board().size()), 13, 80, Map.of(13, 100, 29, 100, 77, 20), 29, 20));
    }

    private HoldemView board() {
        return new HoldemView(6, 6, 13, 29, 77, 0, SEATS, BOARD,
                List.of(), Map.of(), Optional.empty(), Optional.empty());
    }

    private void onlyCards(List<HoldemCard> visible) {
        String wire = buf.toString(StandardCharsets.ISO_8859_1);
        for (var card : HoldemCard.deck()) {
            // 用长度前缀区分同一花色的不同点数。
            assertEquals(card.id(), visible.contains(card), wire.contains((char) card.id().length() + card.id()));
        }
    }

    private void personal(HoldemUpdate update, List<HoldemCard> visible) {
        update.encode(buf);
        onlyCards(visible);
        assertEquals(update, HoldemUpdate.decode(buf));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    public void tableAndAuthorizedManagerReceiveOnlyPublicCardsAndUseDifferentChannels() {
        var publicState = state(-1, false, board());
        var table = new HoldemTableUpdate(WORLD, CENTER, Optional.of(publicState), new HoldemTime(412, 1900));
        table.encode(buf);
        onlyCards(BOARD);
        assertEquals(table, HoldemTableUpdate.decode(buf));
        assertEquals(0, buf.readableBytes());
        var manager = state(-1, true, board());
        personal(new HoldemUpdate(Optional.of(manager), true, new HoldemTime(412, 1900)), BOARD);
        assertThrows(IllegalArgumentException.class, () -> new HoldemTableUpdate(WORLD, CENTER, Optional.of(manager)));
        assertThrows(IllegalArgumentException.class, () -> new HoldemTableUpdate(WORLD, CENTER.above(), Optional.of(publicState)));
        var empty = new HoldemTableUpdate(WORLD, CENTER, Optional.empty());
        empty.encode(buf);
        assertEquals(empty, HoldemTableUpdate.decode(buf));
        personal(new HoldemUpdate(Optional.empty(), false), List.of());
    }

    private HoldemState mixed(int self, HoldemDrivers drivers, boolean clear, boolean replacing) {
        return new HoldemState(WORLD, CENTER, TABLE, ROUND, board(), NAMES, self, -1, 0, true,
                self >= 0, self >= 0, self >= 0 ? 73 : 0, 0, Optional.empty(), clear, HoldemMotion.still(5),
                drivers, self >= 0, replacing);
    }

    @Test
    public void maidIdentifiersNeverEnterBoardBytesAndManagedSeatsKeepTheirPlayerNames() {
        var maid = new UUID(0x291077aa55bbccddL, 0x341207ff0210acbeL);
        var d = new HoldemDrivers(Map.of(), Set.of(29), Map.of(29, maid),
                Set.of(77), Set.of(29, 77), Set.of());
        var mine = mixed(13, d, false, true);
        assertTrue(mine.managementDialog());
        assertFalse(mine.confirming());
        assertEquals("丙", mine.names().get(77));
        assertTrue(d.maidId(29).isEmpty());
        personal(new HoldemUpdate(Optional.of(mine), true), BOARD);
        var anonymous = new HoldemDrivers(Map.of(), Set.of(29), Map.of(), d.managed(), d.absent(), Set.of());
        HoldemCodec.writeBoard(buf, mine);
        var fromBoard = HoldemCodec.readBoard(buf, WORLD, CENTER);
        assertEquals(mixed(-1, anonymous, false, false), fromBoard);
        assertEquals(0, buf.readableBytes());
        assertThrows(IllegalArgumentException.class, () -> mixed(-1, d, false, false));
        assertThrows(IllegalArgumentException.class, () -> mixed(13, d, true, true));
    }

    @Test
    public void companionBadgesAndMissingChairsUseLogicalSeatsAndRejectConflictingDrivers() {
        var maid = new UUID(7, 1);
        var cpu = Map.of(77, ComputerAppearance.CAT);
        var d = new HoldemDrivers(cpu, Set.of(29), Map.of(29, maid), Set.of(), Set.of(77), Set.of(77));
        assertEquals(Optional.of(maid), d.maidId(29));
        assertTrue(d.maidId(77).isEmpty());
        var s = new HoldemState(WORLD, CENTER, TABLE, ROUND, board(), NAMES, 13, -1, 0, false,
                false, true, 88, 0, Optional.empty(), false, HoldemMotion.still(5), d, false, false);
        personal(new HoldemUpdate(Optional.of(s), false), BOARD);
        var none = Set.<Integer>of();
        assertThrows(IllegalArgumentException.class,
                () -> new HoldemDrivers(cpu, Set.of(77), Map.of(), none, none, none));
        assertThrows(IllegalArgumentException.class,
                () -> new HoldemDrivers(cpu, none, Map.of(), Set.of(77), none, none));
        assertThrows(IllegalArgumentException.class,
                () -> new HoldemDrivers(cpu, none, Map.of(29, maid), none, none, none));
        assertThrows(IllegalArgumentException.class,
                () -> mixed(13, new HoldemDrivers(cpu, none, Map.of(), none, none, Set.of(4)), false, false));
        assertThrows(IllegalArgumentException.class, () -> mixed(77, d, false, false));
    }

    @Test
    public void foldedParticipantReceivesShowdownAndScoreButCannotExposeTheirCardsToAnotherPlayer() {
        var best = BestFive.evaluate(Stream.concat(BOARD.stream(), FIRST.stream()).toList());
        var pot = new Pot(220, List.of(29, 13), Map.of(13, 110, 29, 110));
        var change = new HandResult.Change(100, 0, 110, 10, 1_010);
        var result = new HandResult(List.of(new HandResult.Pool(pot, Map.of(13, best, 29, best))),
                Map.of(13, change, 29, change, 77, new HandResult.Change(20, 0, 0, -20, 980)));
        var score = new MatchScore(6, MatchScore.Reason.HAND_LIMIT,
                Map.of(13, 1_010, 29, 1_010, 77, 980), Map.of(13, 10, 29, 10, 77, -20));
        for (int self : List.of(13, 77)) {
            var own = self == 77 ? THIRD : FIRST;
            var view = new HoldemView(6, 6, 13, 29, 77, 0, SEATS, BOARD, own, Map.of(13, FIRST, 29, SECOND),
                    Optional.of(result), Optional.of(score));
            var s = state(self, true, view);
            personal(new HoldemUpdate(Optional.of(s), false), Stream.of(BOARD, FIRST, SECOND, own)
                    .flatMap(List::stream).toList());
            assertThrows(IllegalArgumentException.class, () -> state(-1, false, view));
            assertThrows(IllegalArgumentException.class, () -> new HoldemTableUpdate(WORLD, CENTER, Optional.of(s)));
        }
        var bad = new HoldemView(6, 6, 13, 29, 77, 0, SEATS, BOARD, FIRST, Map.of(77, THIRD),
                Optional.empty(), Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> state(13, true, bad));
    }

    @Test
    public void alreadyRevealedEqualCategoryKeepsItsTimingFromOnlyPublicShowdownCards() {
        var board = Stream.of("clubs_3", "diamonds_6", "hearts_7", "spades_8", "hearts_j")
                .map(HoldemCard::fromId).toList();
        var first = List.of(HoldemCard.fromId("hearts_k"), HoldemCard.fromId("clubs_k"));
        var second = List.of(HoldemCard.fromId("hearts_q"), HoldemCard.fromId("clubs_q"));
        var best = BestFive.evaluate(Stream.concat(board.stream(), first.stream()).toList());
        var pool = new HandResult.Pool(new Pot(220, List.of(13, 29), Map.of(13, 220)), Map.of(13, best), true);
        var result = new HandResult(List.of(pool), Map.of(
                13, new HandResult.Change(100, 0, 220, 120, 1120),
                29, new HandResult.Change(100, 0, 0, -100, 900),
                77, new HandResult.Change(20, 0, 0, -20, 980)), 20_000, true);
        var view = new HoldemView(1, 6, 13, 29, 77, 0, SEATS, board, first, Map.of(13, first, 29, second),
                Optional.of(result), Optional.empty());
        var s = new HoldemState(WORLD, CENTER, TABLE, ROUND, view, NAMES, 13, -1, 0, false,
                false, true, 982, 0, Optional.empty(), false, HoldemMotion.still(5).withEvents(3, true, List.of()));
        assertEquals(5_500, result.payoutStartMillis(0));
        personal(new HoldemUpdate(Optional.of(s), false), Stream.of(board, first, second).flatMap(List::stream).toList());
    }

    @Test
    public void uncalledHandDoesNotEncodeTheWinnerCardsOrRankForAFoldedPlayer() {
        var rows = List.of(new HoldemView.Seat(13, 2, 1_030, 20, 0, false),
                new HoldemView.Seat(29, 5, 990, 10, 0, true),
                new HoldemView.Seat(77, 7, 980, 20, 0, true));
        var pot = new Pot(50, List.of(13), Map.of(13, 50));
        var result = new HandResult(List.of(new HandResult.Pool(pot, Map.of())), Map.of(
                13, new HandResult.Change(60, 40, 50, 30, 1_030),
                29, new HandResult.Change(10, 0, 0, -10, 990),
                77, new HandResult.Change(20, 0, 0, -20, 980)));
        var view = new HoldemView(1, 6, 13, 29, 77, 0, rows, List.of(), THIRD, Map.of(),
                Optional.of(result), Optional.empty());
        personal(new HoldemUpdate(Optional.of(state(77, true, view)), false), THIRD);
    }

    @Test
    public void exactLongAmountsArePreservedUntilServerValidationAndManagementUsesItsOwnRevision() {
        var view = new HoldemView(1, 6, 13, 29, 77, 150, SEATS, List.of(), FIRST, Map.of(),
                Optional.empty(), Optional.empty());
        var decision = new BetDecision(4_294_967_297L, 13, new BetOptions(10, 990, 60, 40, 150, true));
        var s = new HoldemState(WORLD, CENTER, TABLE, ROUND, view, NAMES, 13, 13, 20, false,
                false, true, 871, Long.MIN_VALUE, Optional.of(decision), false, HoldemMotion.still(0));
        personal(new HoldemUpdate(Optional.of(s), false), FIRST);
        var refused = HoldemRequest.bet(s, BetDecision.Action.CALL, 0);
        assertTrue(refused.sequence() > 0);
        personal(new HoldemUpdate(Optional.of(s), false, new HoldemTime(2100, 17900), refused.sequence()), FIRST);
        for (var action : BetDecision.Action.values()) {
            for (long target : new long[]{Long.MIN_VALUE, -1, 0, 100, 160, 260, 1_000, Long.MAX_VALUE}) {
                var request = HoldemRequest.bet(s, action, target);
                assertEquals(s.token(), request.token());
                request.encode(buf);
                assertEquals(request, HoldemRequest.decode(buf));
                assertEquals(0, buf.readableBytes());
            }
        }
        for (var kind : HoldemRequest.Kind.values()) {
            if (kind == HoldemRequest.Kind.BET) continue;
            var request = HoldemRequest.manage(s, kind);
            assertEquals(s.revision(), request.token());
            request.encode(buf);
            assertEquals(request, HoldemRequest.decode(buf));
            assertEquals(0, buf.readableBytes());
        }
    }

    @Test
    public void managementCannotCarryAnExtraSeatOrAmount() {
        HoldemRequest.manage(state(-1, true, board()), HoldemRequest.Kind.CLEAR).encode(buf);
        buf.writeVarInt(13);
        assertThrows(IllegalArgumentException.class, () -> HoldemRequest.decode(buf));
    }

    @Test
    public void malformedPublicBoardSizeIsRejectedBeforeCardAllocation() {
        buf.writeUUID(TABLE);
        buf.writeUUID(ROUND);
        buf.writeVarInt(-1);
        buf.writeVarInt(0);
        buf.writeBoolean(false);
        buf.writeBoolean(false);
        buf.writeByte(0);
        for (int value : List.of(-1, 0, 0, -1, 0)) buf.writeVarInt(value);
        buf.writeByte(2);
        buf.writeBoolean(false);
        buf.writeVarInt(0);
        for (int i = 0; i < 6; i++) buf.writeVarInt(i);
        buf.writeVarInt(Integer.MAX_VALUE);
        assertThrows(IllegalArgumentException.class, () -> HoldemCodec.readBoard(buf, WORLD, CENTER));
    }
}
