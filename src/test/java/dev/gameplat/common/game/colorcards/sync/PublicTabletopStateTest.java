package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import dev.gameplat.engine.games.colorcards.view.PublicTurn;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.DRAW;
import static org.junit.Assert.*;

public class PublicTabletopStateTest {
    private static final UUID A = new UUID(1, 1);
    private static final UUID B = new UUID(1, 2);
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private long now;

    private ColorCardsSession deal(List<String> prefix, CardColor... rolls) {
        var ids = new ArrayList<>(prefix);
        for (var card : StandardDeck.CURRENT.contents()) if (!ids.contains(card.id())) ids.add(card.id());
        var random = RoundRandom.scripted(7, List.of(20, 10), ids, 20, List.of(rolls), StandardDeck.CURRENT);
        return SessionFixture.start(new UUID(1, 0), List.of(new Member(A, 1, 20), new Member(B, 3, 10)),
                Map.of(), random, () -> now, () -> {});
    }

    // 每次使用新连接，只解析首个桌面包，不读取玩家面板、存档或动作历史。
    private ColorCardsTabletop join(ColorCardsSession session) {
        var tracker = new TabletopTracker();
        tracker.observe(WORLD, BlockPos.ZERO, session.tabletop());
        var packets = new ArrayList<TabletopUpdate>();
        tracker.flush(packets::add);
        assertEquals(1, packets.size());
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            packets.get(0).encode(buf);
            var decoded = TabletopUpdate.decode(buf);
            assertFalse(buf.isReadable());
            assertEquals(packets.get(0), decoded);
            return decoded.tabletop().orElseThrow();
        } finally {
            buf.release();
        }
    }

    private Token token(ColorCardsSession session, UUID actor) {
        return session.view(actor).personal().orElseThrow().decision().orElseThrow().token();
    }

    private void play(ColorCardsSession session, UUID actor, String id) {
        assertTrue(session.play(actor, token(session, actor), List.of(id)).accepted());
    }

    private void finishEffect(ColorCardsSession session) {
        assertEquals(2_000, join(session).turn().orElseThrow().transitionMillis());
        now += 1_999;
        assertFalse(session.tick());
        now++;
        assertTrue(session.tick());
    }

    @Test
    public void preparationSurvivesPauseWithoutStreamingTheClock() {
        var session = deal(List.of("red/1/1", "red/2/1"));
        var opening = join(session);
        assertTrue(opening.turn().orElseThrow().preparing());
        now += 800;
        assertEquals(opening, join(session));
        session.updatePresence(A, Presence.OFFLINE);
        session.updatePresence(B, Presence.AWAY);
        var paused = join(session);
        assertEquals(ColorCardsTabletop.Phase.PAUSED, paused.phase());
        assertEquals(opening.turn(), paused.turn());
        session.updatePresence(A, Presence.SEATED);
        session.updatePresence(B, Presence.SEATED);
        now += 1200;
        assertTrue(session.tick());
        assertFalse(join(session).turn().orElseThrow().preparing());
    }

    @Test
    public void reflectedAttackAndLightningShareTheCorrectPhysicalSeat() {
        var session = deal(List.of("none/lightning/1", "red/draw_two/1", "red/reverse/1", "none/shield/1",
                "red/0/1", "red/1/1", "blue/0/1", "blue/1/1", "blue/2/1", "blue/3/1",
                "blue/4/1", "blue/5/1", "blue/6/1", "blue/7/1", "red/9/1"), BLUE, GREEN, RED);
        now += 2000;
        assertTrue(session.tick());
        play(session, A, "none/lightning/1");
        var first = join(session);
        assertEquals(NONE, first.piles().faceColor());
        assertEquals(new PublicTurn.Bolt(3, RED, false), first.turn().orElseThrow().bolt().orElseThrow());
        finishEffect(session);
        play(session, B, "red/draw_two/1");
        finishEffect(session);
        play(session, A, "red/reverse/1");
        finishEffect(session);
        var reflected = join(session);
        var turn = reflected.turn().orElseThrow();
        assertEquals(new PublicTurn(10, false, false, 2, Optional.of(new PublicTurn.Bolt(4, RED, true))), turn);
        var target = reflected.hands().stream().filter(hand -> hand.seat() == turn.seat()).findFirst().orElseThrow();
        assertEquals(3, target.chairIndex());
        assertEquals(Optional.of(B), target.operator());
        play(session, B, "none/shield/1");
        // 护盾抵消汽水，展示结束后才给同席普通 +2 的独立响应窗口。
        finishEffect(session);
        assertEquals(new PublicTurn(10, false, false, 2, Optional.empty()), join(session).turn().orElseThrow());
        assertTrue(session.view(B).personal().orElseThrow().decision().orElseThrow().automatic());
        now += 2_999;
        assertFalse(session.tick());
        assertEquals(5, session.view(B).personal().orElseThrow().hand().size());
        now++;
        assertTrue(session.tick());
        assertEquals(7, session.view(B).personal().orElseThrow().hand().size());
        finishEffect(session);
        assertEquals(new PublicTurn(20, false, false, 0, Optional.empty()), join(session).turn().orElseThrow());
    }

    @Test
    public void oneCardFollowsVacancyAndReplacementUntilDraw() {
        var session = deal(List.of("red/clear_color/1", "red/8/1", "red/0/1", "blue/1/1",
                "red/1/1", "blue/2/1", "red/2/1", "blue/3/1", "red/3/1", "blue/4/1",
                "red/4/1", "blue/5/1", "green/8/1", "blue/6/1", "red/9/1"));
        now += 2000;
        assertTrue(session.tick());
        play(session, A, "red/clear_color/1");
        assertTrue(join(session).hands().get(0).oneCardLeft());
        assertTrue(session.yieldSeat(A));
        var vacant = join(session).hands().get(0);
        assertTrue(vacant.operator().isEmpty());
        assertTrue(vacant.oneCardLeft());
        var replacement = new UUID(1, 3);
        assertTrue(session.takeOverSeat(20, replacement, "E", false));
        assertTrue(join(session).hands().get(0).oneCardLeft());
        play(session, B, "red/8/1");
        assertTrue(session.act(replacement, token(session, replacement), DRAW).accepted());
        assertFalse(join(session).hands().get(0).oneCardLeft());
    }

    @Test
    public void inconsistentPublicStatesAreRejected() {
        var state = join(deal(List.of("red/1/1", "red/2/1")));
        var hand = state.hands().get(0);
        var duplicate = new ColorCardsTabletop.Hand(hand.seat(), 3, Optional.of(B), 7);
        assertThrows(IllegalArgumentException.class, () -> new ColorCardsTabletop(state.tableId(),
                state.roundId(), state.phase(), state.piles(), List.of(hand, duplicate), state.turn()));
        assertThrows(IllegalArgumentException.class, () -> new PublicTurn(10, false, true, 0, Optional.empty(), -1));
        assertThrows(IllegalArgumentException.class, () -> new PublicTurn(10, false, true, 0, Optional.empty(), 3001));
        assertThrows(IllegalArgumentException.class, () -> new PublicTurn(10, true, true, 0, Optional.empty(), 900));
        var unknown = new PublicTurn(99, false, true, 0, Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> new ColorCardsTabletop(state.tableId(),
                state.roundId(), state.phase(), state.piles(), state.hands(), Optional.of(unknown)));
        assertThrows(IllegalArgumentException.class, () -> new PublicTurn(10, false, true, 13, Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new PublicTurn(10, true, true, 2, Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new PublicTurn.Bolt(9, BLUE, false));
        assertThrows(IllegalArgumentException.class, () -> new PublicTurn.Bolt(2, NONE, false));
    }

    @Test
    public void closingBeforeLightningReturnsRemovesActiveEffects() {
        var session = deal(List.of("red/clear_color/1", "none/lightning/1", "red/0/1", "blue/1/1",
                "red/1/1", "blue/2/1", "red/2/1", "blue/3/1", "red/3/1", "blue/4/1",
                "red/4/1", "blue/5/1", "green/6/1", "blue/6/1", "red/9/1"), BLUE);
        now += 2000;
        assertTrue(session.tick());
        play(session, A, "red/clear_color/1");
        play(session, B, "none/lightning/1");
        assertTrue(join(session).turn().orElseThrow().bolt().isPresent());
        finishEffect(session);
        play(session, A, "green/6/1");
        var end = join(session);
        assertEquals(ColorCardsTabletop.Phase.SETTLED, end.phase());
        assertTrue(end.turn().isEmpty());
        assertEquals(GREEN, end.piles().faceColor());
    }
}
