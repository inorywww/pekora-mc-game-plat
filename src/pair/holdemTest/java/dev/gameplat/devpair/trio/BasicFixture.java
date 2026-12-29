package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.texasholdem.persistence.HoldemNbt;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.common.world.table.TableSeats;
import dev.gameplat.engine.control.SeatControl;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.UUID;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.*;

/** T5-A 只在带标记的新世界运行。一个客户端对一个普通电脑，首手预置，之后正常洗牌。 */
final class BasicFixture {
    static final int CHAIRS = (1 << 1) | (1 << 5);
    private static final Logger LOG = LogUtils.getLogger();
    private static int ticks;
    private static UUID round;
    private static String previous = "";

    static void tick(TableBlockEntity table, MinecraftServer server) {
        var a = server.getPlayerList().getPlayerByName("TableA");
        if (a == null || !has("online-a")) return;
        check(++ticks < 6400 && server.getPlayerCount() == 1, "T5-A timeout or unexpected player");
        if (ticks == 140) {
            var chairs = TableSeats.at(a.level(), CENTER);
            check(chairs.size() == 2 && chairs.get(0).index() == 1 && chairs.get(1).index() == 5, "two chairs");
            RoomViews.sit(a, chairs.get(0).chair());
        }
        if (ticks == 200) mark("basic", true);
        if (ticks < 200) return;
        if (has("basic-a")) {
            check(round != null && !table.hasActiveMatch() && table.room().members().size() == 1, "T5-A room");
            LOG.info("[T5A] PASS round={} frames={}", round, read("basic-a"));
            mark("complete", true);
            return;
        }
        var session = table.activeSession(HoldemSession.class).orElse(null);
        if (session == null) return;
        if (round == null) {
            session = opening(table, a, session);
            round = session.roundId();
        }
        check(round.equals(session.roundId()) && !session.paused(), "unexpected match change");
        var m = session.match();
        var view = m.viewFor(a.getUUID());
        var tag = view.handNumber() + "/" + view.board().size() + "/" + m.snapshot().phase()
                + "/" + m.actor().orElse(-1) + "/" + m.readingResult();
        if (previous.equals(tag)) return;
        previous = tag;
        LOG.info("[T5A] SERVER nano={} stage={} elapsed={} left={} pot={} actions={}",
                System.nanoTime(), tag, session.time().elapsed(), session.time().remaining(), view.pot(),
                session.motion().actions());
    }

    private static HoldemSession opening(TableBlockEntity table, ServerPlayer a, HoldemSession original) {
        check(original.members().size() == 2 && original.computers().bySeat().size() == 1
                && original.match().showingDeal(), "start via fill");
        // 沿用房间实际分配的身份。固定抽庄、底牌与第一把公共牌，保留自动起注和发牌时间轴。
        var fixture = HoldemSession.start(table.tableId(), original.members(), original.names(),
                original.computers(), 42L, SeatSession.MILLIS, () -> {}, () -> {});
        var snapshot = HoldemNbt.write(fixture);
        fixture.controls().close();
        var deck = new ArrayList<>(HoldemCard.deck());
        var top = new String[]{"hearts_10", "hearts_q", "diamonds_3", "diamonds_q", "spades_8",
                "clubs_a", "diamonds_k", "spades_q", "spades_9", "hearts_j", "spades_4", "clubs_2"};
        for (int i = 0; i < top.length; i++) Collections.swap(deck, i, deck.indexOf(HoldemCard.fromId(top[i])));
        var cards = new ListTag();
        for (var card : deck) cards.add(StringTag.valueOf(card.id()));
        snapshot.put("Deck", cards);
        var nbt = table.saveWithFullMetadata();
        nbt.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, snapshot);
        table.load(nbt);
        RoomViews.inspect(a, table);
        var current = table.activeSession(HoldemSession.class).orElseThrow();
        int bot = current.computers().bySeat().keySet().iterator().next();
        check(current.match().viewFor(a.getUUID()).dealer() == bot && current.motion().dealing(), "initial deal");
        check(current.assignComputer(bot, current.controls().current(bot).orElseThrow(),
                SeatControl.ComputerRole.REGULAR, 1185L), "ordinary bot");
        return current;
    }
}
