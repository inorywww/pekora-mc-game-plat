package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.network.update.TabletopUpdate;
import dev.gameplat.common.game.colorcards.session.ColorCardsSession;
import dev.gameplat.common.game.colorcards.session.SessionFixture;
import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.room.GameRoom.Member;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.Assert.*;

public class TabletopSyncTest {
    private static final ResourceLocation WORLD = ResourceLocation.tryParse("minecraft:overworld");
    private static final ResourceLocation OTHER = ResourceLocation.tryParse("minecraft:the_nether");
    private static final BlockPos POS = new BlockPos(15, 64, 0);
    private static final UUID TABLE = new UUID(1, 0);
    private static final UUID A = new UUID(2, 1);
    private static final UUID B = new UUID(2, 2);

    private static ColorCardsSession start(UUID table) {
        var ids = new ArrayList<>(List.of(
                "red/1/1", "red/2/1", "red/3/1", "red/4/1", "blue/1/1", "blue/2/1",
                "green/1/1", "green/2/1", "green/3/1", "green/4/1", "blue/3/1", "blue/4/1",
                "none/wild/1", "none/shield/1", "red/7/1"));
        for (var card : StandardDeck.CURRENT.contents()) if (!ids.contains(card.id())) ids.add(card.id());
        var random = RoundRandom.scripted(42, List.of(20, 10), ids, 20, List.of(), StandardDeck.CURRENT);
        long[] clock = {0L};
        var session = SessionFixture.start(table, List.of(new Member(A, 1, 20), new Member(B, 3, 10)),
                Map.of(A, "Alice", B, "Bob"), random, () -> clock[0], () -> {});
        clock[0] += 2_000L;
        assertTrue(session.tick());
        return session;
    }

    private static List<TabletopUpdate> flush(TabletopTracker tracker) {
        var packets = new ArrayList<TabletopUpdate>();
        tracker.flush(packets::add);
        return packets;
    }

    @Test
    public void pauseVacancyAndReplacementKeepTheSamePhysicalRowAndRefreshItsOwner() {
        var tracker = new TabletopTracker();
        var session = start(TABLE);
        var replacement = new UUID(2, 3);
        var opening = session.tabletop();
        tracker.observe(WORLD, POS, opening);
        var first = flush(tracker).get(0);
        assertTrue(session.updatePresence(A, Presence.AWAY));
        assertEquals(opening.hands(), session.tabletop().hands());
        assertFalse(session.canTakeOver(20, replacement, true));
        assertTrue(session.updatePresence(B, Presence.OFFLINE));
        tracker.observe(WORLD, POS, session.tabletop());
        var paused = flush(tracker).get(0).tabletop().orElseThrow();
        assertEquals(ColorCardsTabletop.Phase.PAUSED, paused.phase());
        assertEquals(opening.hands(), paused.hands());

        assertTrue(session.updatePresence(A, Presence.SEATED));
        assertTrue(session.yieldSeat(A));
        tracker.observe(WORLD, POS, session.tabletop());
        var vacant = flush(tracker).get(0).tabletop().orElseThrow();
        assertEquals(new ColorCardsTabletop.Hand(20, 1, Optional.empty(), 7), vacant.hands().get(0));
        assertTrue(session.takeOverSeat(20, replacement, "E", false));
        tracker.observe(WORLD, POS, session.tabletop());
        var updated = flush(tracker).get(0);
        assertEquals(first.key(), updated.key());
        var hands = updated.tabletop().orElseThrow().hands();
        assertEquals(new ColorCardsTabletop.Hand(20, 1, Optional.of(replacement), 7), hands.get(0));
        assertEquals(opening.hands().get(1), hands.get(1));
    }

    @Test
    public void nearbyRequiresSameDimensionAndStrictThreeDimensionalDistance() {
        Vec3 center = Vec3.atCenterOf(POS);
        assertTrue(TabletopTracker.nearby(WORLD, center.add(7.99, 0, 0), WORLD, POS));
        assertFalse(TabletopTracker.nearby(WORLD, center.add(0, 8, 0), WORLD, POS));
        assertFalse(TabletopTracker.nearby(OTHER, center, WORLD, POS));
    }

    @Test
    public void sendsOnlyChangesPerConnectionIncludingExitAndReentry() {
        var watcher = new TabletopTracker();
        var session = start(TABLE);
        var before = session.tabletop();
        watcher.observe(WORLD, POS, before);
        var first = flush(watcher).get(0);
        watcher.observe(WORLD, POS, session.tabletop());
        assertTrue(flush(watcher).isEmpty());
        var second = new TabletopTracker();
        second.observe(WORLD, POS, before);
        assertEquals(List.of(first), flush(second));

        var token = session.view(A).personal().orElseThrow().decision().orElseThrow().token();
        assertTrue(session.play(A, token, List.of("red/1/1")).accepted());
        watcher.observe(WORLD, POS, session.tabletop());
        var changed = flush(watcher);
        assertEquals(1, changed.size());
        assertEquals(6, changed.get(0).tabletop().orElseThrow().hands().get(0).count());
        assertEquals(first.key(), changed.get(0).key());
        assertEquals(2, changed.get(0).sequence());

        var clear = flush(watcher);
        assertEquals(List.of(new TabletopUpdate(3, first.key(), Optional.empty())), clear);
        assertTrue(flush(watcher).isEmpty());
        watcher.observe(WORLD, POS, session.tabletop());
        assertEquals(4, flush(watcher).get(0).sequence());
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            clear.get(0).encode(bytes);
            assertEquals(clear.get(0), TabletopUpdate.decode(bytes));
            assertFalse(bytes.isReadable());
        } finally {
            bytes.release();
        }
    }

    @Test
    public void rematchReplacementAndDimensionSwitchRetireOnlyOldKeys() {
        var tracker = new TabletopTracker();
        var other = start(new UUID(1, 1)).tabletop();
        var first = start(TABLE).tabletop();
        tracker.observe(WORLD, POS, first);
        tracker.observe(WORLD, POS.east(5), other);
        assertEquals(2, flush(tracker).size());
        var next = start(TABLE).tabletop();
        tracker.observe(WORLD, POS, next);
        tracker.observe(WORLD, POS.east(5), other);
        var rematch = flush(tracker);
        assertEquals(2, rematch.size());
        assertTrue(rematch.get(0).tabletop().isEmpty());
        assertEquals(first.roundId(), rematch.get(0).key().roundId());
        assertEquals(next, rematch.get(1).tabletop().orElseThrow());

        tracker.observe(WORLD, POS, other);
        var moved = flush(tracker);
        assertEquals(3, moved.size());
        assertEquals(2, moved.stream().filter(p -> p.tabletop().isEmpty()).count());
        assertEquals(other.tableId(), moved.get(2).key().tableId());
        tracker.observe(OTHER, POS, other);
        var across = flush(tracker);
        assertEquals(WORLD, across.get(0).key().dimension());
        assertEquals(OTHER, across.get(1).key().dimension());
    }

    @Test
    public void wireContainsOnlyPublicFieldsEvenWhenSenderHasAPlayablePrivateHand() {
        var session = start(TABLE);
        assertTrue(session.view(A).personal().orElseThrow().decision().isPresent());
        var tracker = new TabletopTracker();
        tracker.observe(WORLD, POS, session.tabletop());
        var update = flush(tracker).get(0);
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            update.encode(bytes);
            assertEquals(update, TabletopUpdate.decode(bytes));
            assertFalse(bytes.isReadable());
            // 独立逐字段读取，避免编解码器同时多写多读而让私牌泄露漏过往返测试。
            bytes.readerIndex(0);
            assertEquals(1, bytes.readVarLong());
            assertEquals(WORLD, bytes.readResourceLocation());
            assertEquals(POS, bytes.readBlockPos());
            assertEquals(TABLE, bytes.readUUID());
            assertEquals(session.roundId(), bytes.readUUID());
            assertTrue(bytes.readBoolean());
            assertEquals(ColorCardsTabletop.Phase.PLAYING, bytes.readEnum(ColorCardsTabletop.Phase.class));
            assertEquals(109, bytes.readVarInt());
            assertEquals(1, bytes.readVarInt());
            assertEquals(CardKind.NUMBER, bytes.readEnum(CardKind.class));
            assertEquals(7, bytes.readByte());
            assertEquals(CardColor.RED, bytes.readEnum(CardColor.class));
            assertFalse(bytes.readBoolean());
            assertEquals(2, bytes.readVarInt());
            for (var id : List.of(A, B)) {
                assertEquals(id.equals(A) ? 20 : 10, bytes.readVarInt());
                assertEquals(id.equals(A) ? 1 : 3, bytes.readByte());
                assertTrue(bytes.readBoolean());
                assertEquals(id, bytes.readUUID());
                assertEquals(7, bytes.readVarInt());
            }
            assertEquals(20, bytes.readVarInt());
            assertFalse(bytes.readBoolean()); // 已完成发牌准备
            assertEquals(0, bytes.readVarInt()); // 不在过渡期
            assertTrue(bytes.readBoolean()); // 顺时针
            assertEquals(0, bytes.readVarInt());
            assertFalse(bytes.readBoolean()); // 无闪电
            assertEquals(0, bytes.readUnsignedByte()); // 首包只有当前快照，无历史动作
            assertEquals(0, bytes.readableBytes());
        } finally {
            bytes.release();
        }
    }
}
