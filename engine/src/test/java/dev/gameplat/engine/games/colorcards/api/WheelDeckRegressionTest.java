package dev.gameplat.engine.games.colorcards.api;

import dev.gameplat.engine.games.colorcards.ColorCardsGame;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.PublicWheel.Stage;
import dev.gameplat.engine.games.colorcards.view.Settlement.Entry;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.BLUE;
import static dev.gameplat.engine.games.colorcards.card.CardColor.RED;
import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.LOSS;
import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.WIN;
import static org.junit.Assert.*;

/** W-18 用完整发牌顺序验证联调牌例，不直接改局面或跳过准备期。 */
public class WheelDeckRegressionTest {
    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final List<Member> MEMBERS = List.of(new Member(A, 3, 10), new Member(B, 0, 11));
    private static final List<Integer> CLOCKWISE = List.of(11, 10);
    private long now;

    @Test
    public void timingSeedKeepsBothAutomaticWindowsAndTheSameFinishAcrossVersions() {
        // 与双端驱动相同，A 在西、B 在北。有牌时出第一张可用数字牌，只有第 4 窗口提前点击。
        for (var deck : List.of(StandardDeck.CURRENT, StandardDeck.WHEEL)) {
            var game = start(RoundRandom.seeded(136910, CLOCKWISE, deck));
            assertEquals("green/0/2", game.exportSnapshot().topCard());
            var drawWindows = new ArrayList<Integer>();
            for (int window = 1; window <= 17; window++) {
                var actor = window % 2 == 1 ? A : B;
                var table = game.view(actor).table().orElseThrow();
                assertEquals(window, table.timer().windowId());
                assertEquals(30_000, table.timer().durationMillis());
                var choice = decision(game, actor);
                if (choice.automatic()) {
                    assertEquals(Set.of(Action.DRAW), choice.actions());
                    drawWindows.add(window);
                    int stock = table.stockSize();
                    if (window == 4) {
                        now += 600;
                        assertTrue(game.act(actor, choice.token(), Action.DRAW).accepted());
                    } else {
                        now += 2_999;
                        assertFalse(game.tick());
                        assertEquals(stock, game.publicPiles().stockSize());
                        advance(game, 1);
                    }
                    assertEquals(stock - 1, game.publicPiles().stockSize());
                } else {
                    var card = choice.playable().stream().filter(c -> c.number() >= 0).findFirst().orElseThrow();
                    play(game, actor, card.id());
                }
            }
            assertEquals(List.of(3, 4, 10, 16), drawWindows);
            assertEquals(List.of(new Entry(11, B, LOSS, 5), new Entry(10, A, WIN, 0)),
                    game.view(A).settlement().orElseThrow().entries());
        }
    }

    @Test
    public void seededWheelAfterAMissedBottleDealsTwiceAndLastWheelWinsImmediately() {
        // A 把汽水传给 B，未命中。B 的转盘和汽水将按 +8、+3 先后交给 A。
        var ids = new ArrayList<>(List.of(
                "none/lightning/1", "none/wheel/1", "red/1/1", "red/2/1",
                "red/7/1", "red/3/1", "blue/2/1", "red/4/1", "blue/3/1", "red/5/1",
                "blue/4/1", "red/6/1", "blue/5/1", "none/wheel/2", "red/9/1"));
        for (Card card : StandardDeck.WHEEL.contents()) if (!ids.contains(card.id())) ids.add(card.id());
        var game = start(RoundRandom.scripted(3, CLOCKWISE, ids, 10, List.of(BLUE, RED)));
        assertEquals(3, game.exportSnapshot().formatVersion());
        play(game, A, "none/lightning/1");
        advance(game, 2_000);
        play(game, B, "none/wheel/1");
        checkPhase(game, Stage.SPIN, 6);
        advance(game, 2_000);
        checkPhase(game, Stage.BRAKE, 6);
        advance(game, 1_000);
        checkPhase(game, Stage.DEAL, 14);
        advance(game, 1_500);
        checkPhase(game, Stage.PASS, 14);
        advance(game, 1_000);
        checkPhase(game, Stage.SODA, 17);
        advance(game, 1_000);
        assertEquals(30_000, game.view(A).table().orElseThrow().remainingMillis());

        play(game, A, "red/1/1");
        play(game, B, "red/2/1", "red/3/1", "red/4/1", "red/5/1", "red/6/1");
        play(game, A, "red/7/1");
        var finish = play(game, B, "none/wheel/2");
        assertTrue(finish.events().stream().noneMatch(e -> e instanceof CardEffect.WheelStarted
                || e instanceof CardEffect.WheelStopped || e instanceof PublicAction.Drew));
        assertEquals(List.of(new Entry(11, B, WIN, 0), new Entry(10, A, LOSS, 15)),
                game.view(A).settlement().orElseThrow().entries());
    }

    private ColorCardsGame start(RoundRandom random) {
        var game = ColorCardsGame.start(MEMBERS, random, () -> now);
        advance(game, 2_000);
        return game;
    }

    private void advance(ColorCardsGame game, long millis) {
        now += millis;
        assertTrue(game.tick());
    }

    private static Decision decision(ColorCardsGame game, UUID actor) {
        return game.view(actor).personal().orElseThrow().decision().orElseThrow();
    }

    private static PublicAction play(ColorCardsGame game, UUID actor, String... ids) {
        var result = game.playWithEvents(actor, decision(game, actor).token(), List.of(ids));
        assertTrue(result.reply().accepted());
        return result.action();
    }

    private static void checkPhase(ColorCardsGame game, Stage stage, int cards) {
        assertEquals(stage, game.publicTurn().orElseThrow().wheel().orElseThrow().stage());
        assertEquals(cards, game.view(A).personal().orElseThrow().hand().size());
        for (var player : List.of(A, B)) {
            assertTrue(game.view(player).personal().orElseThrow().decision().isEmpty());
        }
    }
}
