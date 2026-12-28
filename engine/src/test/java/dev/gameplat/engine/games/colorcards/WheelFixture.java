package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.PublicAction.Event;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.OpenDecision;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave.SeatState;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static org.junit.Assert.*;

/** 使用真实存档和可控时钟。牌序与判色、转盘的种子彼此独立，可在任意一刻重载。 */
final class WheelFixture {
    static final UUID A = new UUID(7, 1), B = new UUID(7, 2);
    static final String CARD = "none/wheel/1";
    static final String SODA = "none/lightning/1";
    static final String REVERSE = "red/reverse/1";
    private static final String TOP = "red/9/1";
    static final List<String> HAND = List.of(CARD, REVERSE, "blue/2/1");
    static final List<String> TARGET = List.of("green/1/1", "green/2/1", "green/3/1", "green/4/1", "green/5/1");
    // 每个种子从独立流首次抽取的下标依次为 0..7，判色流的 3 命中红色，2 未中。
    private static final int[] SEEDS = {3, 0, 10, 1, 6, 7, 9, 2};

    long now;
    ColorCardsGame game;

    WheelFixture(int sector, int power, boolean hit) throws Exception {
        this(sector, power, hit, HAND, 32, 20);
    }

    WheelFixture(int sector, int power, boolean hit, List<String> hand, int stock, int discards) throws Exception {
        var rest = new ArrayList<>(StandardDeck.WHEEL.contents().stream().map(Card::id).toList());
        rest.remove(TOP);
        rest.removeAll(hand);
        rest.removeAll(TARGET);
        if (power > 0) rest.remove(SODA);
        var source = new ArrayList<>(hand);
        // 把其余牌放在出牌者手上，控制两批摸牌跨越回收点的位置。末手用例保留原手牌。
        if (hand.size() == 1) stock = rest.size() - discards;
        source.addAll(rest.subList(stock + discards, rest.size()));
        var save = new ColorCardsSave(3, new UUID(8, 1),
                List.of(new SeatState(2, Optional.of(A), source), new SeatState(0, Optional.of(B), TARGET)),
                Map.of(A, 2, B, 0), rest.subList(0, stock), rest.subList(stock, stock + discards),
                TOP, power == 0 ? Optional.empty() : Optional.of(SODA), RED, RED,
                18, 2, false, true, false, 0, power, false, Optional.empty(), Optional.empty(), 25,
                Optional.of(new OpenDecision(25, 2, "normal", 0, 30_000, 30_000)),
                19, hit ? 3 : 2, 23, false, OptionalInt.empty(), SEEDS[sector], Optional.empty());
        load(save);
    }

    void load(ColorCardsSave save) throws Exception {
        game = ColorCardsGame.restore(save, () -> now);
        assertTrue(game.paused());
        assertEquals(save, game.exportSnapshot());
        now += 50_000;
        assertFalse(game.tick());
        assertTrue(game.updatePresence(A, Presence.SEATED));
        assertTrue(game.updatePresence(B, Presence.SEATED));
        assertFalse(game.paused());
    }

    Decision decision(UUID who) {
        return game.view(who).personal().orElseThrow().decision().orElseThrow();
    }

    List<Event> play(String id) {
        var result = game.playWithEvents(A, decision(A).token(), List.of(id));
        assertTrue(result.reply().accepted());
        return result.action().events();
    }

    List<Event> spinToStop() {
        assertTrue(step(2000).isEmpty());
        return step(1000);
    }

    List<Event> step(long duration) {
        now += duration - 1;
        assertFalse(game.tick());
        assertFalse(game.view(B).table().orElseThrow().timer().hasDecision());
        now++;
        var result = game.tickWithEvents();
        assertTrue(result.advanced());
        assertFalse(game.tick());
        return result.action().events();
    }

    List<Card> target() {
        return game.view(B).personal().orElseThrow().hand();
    }
}
