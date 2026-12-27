package dev.gameplat.engine.games.colorcards.api;

import dev.gameplat.engine.games.colorcards.ColorCardsGame;
import dev.gameplat.engine.games.colorcards.ColorCardsGame.Reply;
import dev.gameplat.engine.games.colorcards.RoundRandom;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Token;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static dev.gameplat.engine.games.colorcards.view.ColorCardsView.Action.*;
import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.LOSS;
import static dev.gameplat.engine.games.colorcards.view.Settlement.Outcome.WIN;
import static org.junit.Assert.*;

/** 4A.3.1：经公开入口 ColorCardsGame 用固定牌序回归规则、报单、收尾、非法请求、超时与结算。 */
public class FixedDeckRegressionTest {
    private static final UUID A_ID = new UUID(0, 1);
    private static final UUID B_ID = new UUID(0, 2);
    private static final UUID C_ID = new UUID(0, 3);
    private static final UUID D_ID = new UUID(0, 4);
    private static final UUID WATCHER = new UUID(0, 99);

    private static final Member A = new Member(A_ID, 0, 10);
    private static final Member B = new Member(B_ID, 1, 11);
    private static final Member C = new Member(C_ID, 2, 12);
    private static final Member D = new Member(D_ID, 3, 13);

    private long now = 1_000L;

    @Test
    public void twoPlayerDocumentExampleFinishesWithAnnouncementsAndSettlement() {
        // 复刻玩法文档「双人收尾」：先消耗前 4/5 张手牌进入桌面红 3，A 剩红 5、蓝 5、蓝 8，B 剩蓝 6、红 9。
        var game = deal(
                List.of(A, B),
                List.of(
                        List.of("red/0/1", "red/1/1", "red/2/1", "red/3/2", "red/5/1", "blue/5/1", "blue/8/1"),
                        List.of("red/7/1", "red/6/1", "red/5/2", "red/4/2", "red/3/1", "blue/6/1", "red/9/1")),
                List.of("red/8/1"), A.seatId(), List.of());

        assertEquals(new Reply(true, false),
                game.play(A_ID, token(game, A_ID), List.of("red/0/1", "red/1/1", "red/2/1", "red/3/2")));
        assertEquals(new Reply(true, false),
                game.play(B_ID, token(game, B_ID), List.of("red/7/1", "red/6/1", "red/5/2", "red/4/2", "red/3/1")));
        // 文档起点确认：桌面红 3，A 剩红 5、蓝 5、蓝 8，B 剩蓝 6、红 9。
        assertEquals("red/3/1", game.view(WATCHER).table().orElseThrow().top().id());
        assertEquals(3, game.view(A_ID).personal().orElseThrow().hand().size());
        assertEquals(2, game.view(B_ID).personal().orElseThrow().hand().size());

        // A 连出红 5、蓝 5 → 剩蓝 8，自动报单，桌面颜色变蓝。
        assertEquals(new Reply(true, true),
                game.play(A_ID, token(game, A_ID), List.of("red/5/1", "blue/5/1")));
        assertEquals(new TableColors(BLUE, BLUE), game.view(WATCHER).table().orElseThrow().colors());

        // B 出蓝 6 → 剩红 9，自动报单。
        assertEquals(new Reply(true, true),
                game.play(B_ID, token(game, B_ID), List.of("blue/6/1")));

        // A 出蓝 8 → 立即获胜，直接归零不报单。
        var lastToken = token(game, A_ID);
        assertEquals(new Reply(true, false), game.play(A_ID, lastToken, List.of("blue/8/1")));

        var end = game.view(A_ID);
        assertEquals(end, game.view(B_ID));
        assertEquals(end, game.view(WATCHER));
        assertTrue(end.table().isEmpty());
        assertTrue(end.personal().isEmpty());
        assertEquals(new Settlement(lastToken.roundId(), List.of(
                new Settlement.Entry(A.seatId(), A_ID, WIN, 0),
                new Settlement.Entry(B.seatId(), B_ID, LOSS, 1))), end.settlement().orElseThrow());
        assertEquals(new Reply(false, false), game.act(B_ID, lastToken, DRAW));
        assertEquals(end, game.view(A_ID));
    }

    @Test
    public void fourPlayerDocumentExampleCounterChainThenFinishesWithFourSeatSettlement() {
        // 复刻玩法文档「四人反制」：A -> B -> C -> D，桌面红 3。
        var game = deal(
                List.of(A, B, C, D),
                List.of(
                        List.of("red/draw_two/1", "blue/draw_two/1", "blue/1/1", "blue/2/1", "blue/3/1", "blue/4/1", "blue/5/1"),
                        List.of("none/wild_draw_four/1", "green/skip/1", "yellow/1/1", "yellow/2/1", "yellow/3/1", "yellow/4/1", "yellow/5/1"),
                        List.of("green/reverse/1", "blue/0/1", "blue/0/2", "blue/6/1", "blue/7/1", "blue/8/1", "blue/9/1"),
                        List.of("none/shield/1", "green/1/1", "green/2/1", "green/3/1", "green/4/1", "green/5/1", "green/6/1")),
                List.of("red/3/1"), A.seatId(), List.of());

        assertEquals(new Reply(true, false), game.play(A_ID, token(game, A_ID), List.of("red/draw_two/1")));
        assertEquals(2, table(game).penalty());

        assertEquals(new Reply(true, false), game.play(B_ID, token(game, B_ID), List.of("none/wild_draw_four/1")));
        assertEquals(Set.of(CHOOSE_COLOR), decision(game, B_ID).actions());
        assertEquals(new Reply(true, false), game.chooseColor(B_ID, token(game, B_ID), GREEN));
        assertEquals(6, table(game).penalty());
        assertEquals(C.seatId(), table(game).actingSeat());

        // C 用绿色反转将 +6 传回 B，方向改为逆时针。
        assertEquals(new Reply(true, false), game.play(C_ID, token(game, C_ID), List.of("green/reverse/1")));
        assertFalse(table(game).clockwise());
        assertEquals(B.seatId(), table(game).actingSeat());
        assertEquals(6, table(game).penalty());

        // B 用绿色跳过将 +6 传给 A。
        assertEquals(new Reply(true, false), game.play(B_ID, token(game, B_ID), List.of("green/skip/1")));
        assertEquals(A.seatId(), table(game).actingSeat());
        assertEquals(6, table(game).penalty());

        // A 跨色打出蓝色摸二，累计 +8 传给 D。
        assertEquals(new Reply(true, false), game.play(A_ID, token(game, A_ID), List.of("blue/draw_two/1")));
        assertEquals(D.seatId(), table(game).actingSeat());
        assertEquals(8, table(game).penalty());
        assertEquals(new TableColors(BLUE, BLUE), table(game).colors());

        // D 用护盾抵消，接下来 C 正常出牌，方向仍为逆时针，牌色仍为蓝色。
        assertEquals(new Reply(true, false), game.play(D_ID, token(game, D_ID), List.of("none/shield/1")));
        assertEquals(0, table(game).penalty());
        assertFalse(table(game).clockwise());
        assertEquals(new TableColors(BLUE, BLUE), table(game).colors());
        finish(game);
        assertEquals(C.seatId(), table(game).actingSeat());
        assertEquals(Set.of(PLAY, DRAW), decision(game, C_ID).actions());

        // 逆时针继续：C 出 4 张顺子（蓝 6~9）剩 2 张，B 摸牌，A 一次出 5 张顺子（蓝 1~5）直接归零获胜！
        assertEquals(new Reply(true, false),
                game.play(C_ID, token(game, C_ID), List.of("blue/6/1", "blue/7/1", "blue/8/1", "blue/9/1")));
        // B 无合法牌，自动期限到达后才摸一张并交给 A。
        assertTrue(decision(game, B_ID).automatic());
        assertEquals(5, game.view(B_ID).personal().orElseThrow().hand().size());
        finish(game);
        assertEquals(6, game.view(B_ID).personal().orElseThrow().hand().size());
        assertEquals(A.seatId(), table(game).actingSeat());
        var winningToken = token(game, A_ID);
        assertEquals(new Reply(true, false),
                game.play(A_ID, winningToken, List.of("blue/1/1", "blue/2/1", "blue/3/1", "blue/4/1", "blue/5/1")));

        var settlement = game.view(WATCHER).settlement().orElseThrow();
        assertEquals(winningToken.roundId(), settlement.roundId());
        assertEquals(4, settlement.entries().size());
        assertEquals(new Settlement.Entry(A.seatId(), A_ID, WIN, 0), settlement.entries().get(0));
        assertEquals(LOSS, settlement.entries().get(1).outcome());
        assertEquals(6, settlement.entries().get(1).remaining()); // B 原剩 5 张 + 摸 1 张
        assertEquals(new Settlement.Entry(C.seatId(), C_ID, LOSS, 2), settlement.entries().get(2));
        assertEquals(new Settlement.Entry(D.seatId(), D_ID, LOSS, 6), settlement.entries().get(3));
        assertEquals(new Reply(false, false), game.play(C_ID, winningToken, List.of("blue/0/1")));
    }

    @Test
    public void publicApiRejectsIllegalActionsWithoutChangingViewOrRandomSequence() {
        var aHand = List.of("red/5/1", "blue/5/1", "blue/6/1", "red/9/1", "red/0/1", "none/wild/1", "none/lightning/1");
        var bHand = List.of("green/1/1", "green/2/1", "green/3/1", "green/4/1", "green/5/1", "green/6/1", "green/7/1");
        var game = deal(List.of(A, B), List.of(aHand, bHand), List.of("red/3/1", "yellow/2/1"),
                A.seatId(), List.of(RED));
        var control = deal(List.of(A, B), List.of(aHand, bHand), List.of("red/3/1", "yellow/2/1"),
                A.seatId(), List.of(RED));

        var tok = token(game, A_ID);
        var beforeA = game.view(A_ID);
        var beforeB = game.view(B_ID);

        // 1. 无参入口拒绝 PLAY / CHOOSE_COLOR 与错误阶段动作。
        for (Action action : List.of(PLAY, CHOOSE_COLOR, KEEP, PASS_BONUS, ACCEPT_LIGHTNING, ACCEPT_PENALTY)) {
            assertEquals(action.name(), new Reply(false, false), game.act(A_ID, tok, action));
        }
        // 2. 越权、旁观者、错对局 ID、错席位、错序号。
        assertEquals(new Reply(false, false), game.act(B_ID, tok, DRAW));
        assertEquals(new Reply(false, false), game.act(WATCHER, tok, DRAW));
        assertEquals(new Reply(false, false), game.act(A_ID, new Token(new UUID(9, 9), tok.number(), tok.seat()), DRAW));
        assertEquals(new Reply(false, false), game.act(A_ID, new Token(tok.roundId(), tok.number() + 1, tok.seat()), DRAW));
        assertEquals(new Reply(false, false), game.act(A_ID, new Token(tok.roundId(), tok.number(), B.seatId()), DRAW));

        // 3. 非法选牌与选色：空列表、不匹配首牌、混搭组合、9 接 0、重复 ID、他人手牌、未知 ID、非选色期选色。
        assertEquals(new Reply(false, false), game.play(A_ID, tok, List.of()));
        assertEquals(new Reply(false, false), game.play(A_ID, tok, List.of("blue/6/1")));
        assertEquals(new Reply(false, false), game.play(A_ID, tok, List.of("red/5/1", "blue/5/1", "blue/6/1")));
        assertEquals(new Reply(false, false), game.play(A_ID, tok, List.of("red/9/1", "red/0/1", "red/1/1")));
        assertEquals(new Reply(false, false), game.play(A_ID, tok, List.of("red/5/1", "red/5/1")));
        assertEquals(new Reply(false, false), game.play(A_ID, tok, List.of("green/1/1")));
        assertEquals(new Reply(false, false), game.play(A_ID, tok, List.of("no/such/card")));
        assertEquals(new Reply(false, false), game.chooseColor(A_ID, tok, BLUE));
        assertEquals(new Reply(false, false), game.chooseColor(A_ID, tok, NONE));
        assertEquals(new Reply(false, false), game.chooseColor(A_ID, tok, null));

        // 拒绝后视图零变化。
        assertEquals(beforeA, game.view(A_ID));
        assertEquals(beforeB, game.view(B_ID));

        // 4. 进入选色窗口后校验非法选色，再正常执行闪电与对照局核对随机结果一致。
        assertEquals(new Reply(true, false), game.play(A_ID, tok, List.of("none/wild/1")));
        var colorTok = token(game, A_ID);
        assertEquals(new Reply(false, false), game.chooseColor(A_ID, colorTok, NONE));
        assertEquals(new Reply(false, false), game.chooseColor(A_ID, colorTok, null));
        assertEquals(new Reply(false, false), game.chooseColor(B_ID, colorTok, RED));
        assertEquals(new Reply(false, false), game.chooseColor(A_ID, tok, RED));
        assertEquals(new Reply(true, false), game.chooseColor(A_ID, colorTok, RED));

        // 对照局走完全相同的合法步骤，验证闪电判定命中结果与剩余手牌一致。
        assertEquals(new Reply(true, false), control.play(A_ID, token(control, A_ID), List.of("none/wild/1")));
        assertEquals(new Reply(true, false), control.chooseColor(A_ID, token(control, A_ID), RED));
        finish(game, control);
        assertEquals(8, game.view(B_ID).personal().orElseThrow().hand().size());
        assertEquals(control.view(B_ID).personal().orElseThrow().hand(), game.view(B_ID).personal().orElseThrow().hand());
        finish(game, control);
        assertEquals(new Reply(true, false), game.play(A_ID, token(game, A_ID), List.of("none/lightning/1")));
        assertEquals(new Reply(true, false), control.play(A_ID, token(control, A_ID), List.of("none/lightning/1")));
        finish(game, control);
        assertFalse(table(game).lightningHit());
        assertEquals(10, game.view(B_ID).personal().orElseThrow().hand().size());
        // 两局的 roundId 独立生成，比较实际手牌、操作和窗口序号。
        assertEquals(control.view(B_ID).personal().orElseThrow().hand(), game.view(B_ID).personal().orElseThrow().hand());
        finish(game, control);
        assertEquals(decision(control, B_ID).actions(), decision(game, B_ID).actions());
        assertEquals(decision(control, B_ID).playable(), decision(game, B_ID).playable());
        assertEquals(token(control, B_ID).number(), token(game, B_ID).number());
        assertEquals(table(control), table(game));
    }

    @Test
    public void announcementReTriggersAfterDrawAndNeverRepeatsWhileStayingAtOne() {
        // 路径一：2 张打万能牌报单 -> 选色保持 1 张不重复报单 -> 被罚摸补回 3 张 -> 连出 2 张再次报单 -> 直接归零不报单。
        var game = deal(
                List.of(A, B),
                List.of(
                        List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1", "none/wild/1", "red/5/1"),
                        List.of("red/6/1", "red/draw_two/1", "red/7/1", "red/8/1", "blue/0/1", "blue/1/1", "blue/2/1")),
                List.of("red/9/1", "red/5/2", "red/7/2"), A.seatId(), List.of());

        assertEquals(new Reply(true, false),
                game.play(A_ID, token(game, A_ID), List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1")));
        assertEquals(new Reply(true, false), game.play(B_ID, token(game, B_ID), List.of("red/6/1")));

        // 2 张 -> 1 张，出万能牌当步报单；随后的选色维持 1 张，不得再次报单。
        assertEquals(new Reply(true, true), game.play(A_ID, token(game, A_ID), List.of("none/wild/1")));
        assertEquals(new Reply(true, false), game.chooseColor(A_ID, token(game, A_ID), RED));

        // B 打红摸二，A 接受罚摸补回 2 张（red/5/2, red/7/2），手牌变 3 张。
        assertEquals(new Reply(true, false), game.play(B_ID, token(game, B_ID), List.of("red/draw_two/1")));
        assertTrue(decision(game, A_ID).automatic());
        assertEquals(1, game.view(A_ID).personal().orElseThrow().hand().size());
        finish(game);
        assertEquals(3, game.view(A_ID).personal().orElseThrow().hand().size());
        assertEquals(new Reply(true, false), game.play(B_ID, token(game, B_ID), List.of("red/7/1")));
        // 3 张 -> 1 张，再次触发报单。
        assertEquals(new Reply(true, true), game.play(A_ID, token(game, A_ID), List.of("red/5/1", "red/5/2")));
        assertEquals(new Reply(true, false), game.play(B_ID, token(game, B_ID), List.of("red/8/1")));
        assertEquals(new Reply(true, false), game.play(A_ID, token(game, A_ID), List.of("red/7/2")));
        assertEquals(WIN, game.view(A_ID).settlement().orElseThrow().entries().get(0).outcome());

        // 路径二：防御护盾从 2 张降至 1 张也触发报单。
        var defense = deal(
                List.of(A, B),
                List.of(
                        List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1", "none/shield/1", "red/5/1"),
                        List.of("red/draw_two/1", "red/6/1", "red/7/1", "red/8/1", "blue/0/1", "blue/1/1", "blue/2/1")),
                List.of("red/9/1"), A.seatId(), List.of());

        assertEquals(new Reply(true, false),
                defense.play(A_ID, token(defense, A_ID), List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1")));
        assertEquals(new Reply(true, false), defense.play(B_ID, token(defense, B_ID), List.of("red/draw_two/1")));
        assertEquals(new Reply(true, true), defense.play(A_ID, token(defense, A_ID), List.of("none/shield/1")));
    }

    @Test
    public void specialCardFinishesAndActiveLightningBlocksLastLightningCard() {
        // 场景 A：场上已有未命中闪电时，仅剩第二道闪电不能收尾，视图 playable 不包含它；闪电消失后可用闪电收尾。
        var boltScene = deal(
                List.of(A, B),
                List.of(
                        List.of("red/0/1", "none/lightning/1", "red/6/1", "red/7/1", "red/8/1", "blue/1/1", "none/shield/1"),
                        List.of("red/1/1", "red/2/1", "red/3/1", "red/4/1", "red/5/1", "red/9/2", "none/lightning/2")),
                List.of("red/9/1", "red/3/2"), A.seatId(), List.of(BLUE, RED));

        assertEquals(new Reply(true, false), boltScene.play(A_ID, token(boltScene, A_ID), List.of("red/0/1")));
        assertEquals(new Reply(true, false),
                boltScene.play(B_ID, token(boltScene, B_ID), List.of("red/1/1", "red/2/1", "red/3/1", "red/4/1", "red/5/1")));
        assertEquals(new Reply(true, false), boltScene.play(A_ID, token(boltScene, A_ID), List.of("red/6/1")));
        assertEquals(new Reply(true, true), boltScene.play(B_ID, token(boltScene, B_ID), List.of("red/9/2")));
        // 现在 B 只剩最后一张闪电 none/lightning/2；A 打出第一道闪电，B 判定未中（BLUE != RED），闪电仍在场！
        assertEquals(new Reply(true, false), boltScene.play(A_ID, token(boltScene, A_ID), List.of("none/lightning/1")));
        assertEquals(3, table(boltScene).lightningPower());
        // B 的第二道闪电不可用，自动摸到红 3 后直接传回 A。
        assertTrue(boltScene.view(B_ID).personal().orElseThrow().decision().isEmpty());
        assertEquals(1, boltScene.view(B_ID).personal().orElseThrow().hand().size());
        finish(boltScene);
        assertEquals(2, boltScene.view(B_ID).personal().orElseThrow().hand().size());
        assertTrue(table(boltScene).lightningHit());
        assertEquals(new Reply(true, false), boltScene.act(A_ID, token(boltScene, A_ID), ACCEPT_LIGHTNING));
        assertEquals(0, table(boltScene).lightningPower());
        finish(boltScene);
        assertEquals(new Reply(true, false), boltScene.play(A_ID, token(boltScene, A_ID), List.of("red/7/1")));
        assertEquals(new Reply(true, true), boltScene.play(B_ID, token(boltScene, B_ID), List.of("red/3/2")));
        assertEquals(new Reply(true, false), boltScene.play(A_ID, token(boltScene, A_ID), List.of("red/8/1")));
        // 场上无闪电，B 用最后一张闪电成功收尾获胜。
        assertEquals(new Reply(true, false), boltScene.play(B_ID, token(boltScene, B_ID), List.of("none/lightning/2")));
        assertEquals(WIN, boltScene.view(B_ID).settlement().orElseThrow().entries().get(1).outcome());

        // 场景 B：A 摸到红清空后结束回合。B 无牌可接自动摸一张，A 在新回合清空获胜。
        var clearDrawWin = deal(
                List.of(A, B),
                List.of(
                        List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1", "red/6/1", "red/5/1"),
                        List.of("red/7/1", "red/8/1", "blue/0/1", "blue/1/1", "blue/2/1", "blue/3/1", "blue/4/1")),
                List.of("red/9/1", "red/clear_color/1"), A.seatId(), List.of());

        assertEquals(new Reply(true, false),
                clearDrawWin.play(A_ID, token(clearDrawWin, A_ID), List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1")));
        assertEquals(new Reply(true, false), clearDrawWin.play(B_ID, token(clearDrawWin, B_ID), List.of("red/7/1")));
        assertEquals(new Reply(true, true), clearDrawWin.play(A_ID, token(clearDrawWin, A_ID), List.of("red/6/1")));
        assertEquals(new Reply(true, false), clearDrawWin.play(B_ID, token(clearDrawWin, B_ID), List.of("red/8/1")));
        var drawToken = token(clearDrawWin, A_ID);
        assertEquals(new Reply(true, false), clearDrawWin.act(A_ID, drawToken, DRAW));
        finish(clearDrawWin);
        assertEquals(6, clearDrawWin.view(B_ID).personal().orElseThrow().hand().size());
        assertNotEquals(drawToken, token(clearDrawWin, A_ID));
        assertEquals(new Reply(false, false), clearDrawWin.play(A_ID, drawToken, List.of("red/clear_color/1")));
        assertEquals(new Reply(true, false), clearDrawWin.play(A_ID, token(clearDrawWin, A_ID), List.of("red/clear_color/1")));
        assertEquals(WIN, clearDrawWin.view(A_ID).settlement().orElseThrow().entries().get(0).outcome());

        // 场景 C：只剩最后一张护盾同时面对闪电命中与普通 +8，护盾抵消闪电后立即归零获胜，免除 +8。
        var shieldWin = deal(
                List.of(A, B, C),
                List.of(
                        List.of("red/clear_color/1", "red/0/1", "red/1/1", "red/2/1", "red/3/1", "none/lightning/1", "none/shield/1"),
                        List.of("red/6/1", "none/wild_draw_four/1", "blue/0/1", "blue/1/1", "blue/2/1", "blue/3/1", "blue/4/1"),
                        List.of("red/7/1", "none/wild_draw_four/2", "green/0/1", "green/1/1", "green/2/1", "green/3/1", "green/4/1")),
                List.of("red/9/1"), A.seatId(), List.of(BLUE, GREEN, RED));

        assertEquals(new Reply(true, false), shieldWin.play(A_ID, token(shieldWin, A_ID), List.of("red/clear_color/1")));
        assertEquals(new Reply(true, false), shieldWin.play(B_ID, token(shieldWin, B_ID), List.of("red/6/1")));
        assertEquals(new Reply(true, false), shieldWin.play(C_ID, token(shieldWin, C_ID), List.of("red/7/1")));
        assertEquals(new Reply(true, true), shieldWin.play(A_ID, token(shieldWin, A_ID), List.of("none/lightning/1")));
        finish(shieldWin);
        assertEquals(new Reply(true, false), shieldWin.play(B_ID, token(shieldWin, B_ID), List.of("none/wild_draw_four/1")));
        assertEquals(new Reply(true, false), shieldWin.chooseColor(B_ID, token(shieldWin, B_ID), RED));
        finish(shieldWin);
        assertEquals(new Reply(true, false), shieldWin.play(C_ID, token(shieldWin, C_ID), List.of("none/wild_draw_four/2")));
        assertEquals(new Reply(true, false), shieldWin.chooseColor(C_ID, token(shieldWin, C_ID), RED));
        finish(shieldWin);
        assertEquals(8, table(shieldWin).penalty());
        assertTrue(table(shieldWin).lightningHit());
        assertEquals(Set.of(PLAY, ACCEPT_LIGHTNING), decision(shieldWin, A_ID).actions());
        assertEquals(new Reply(true, false), shieldWin.play(A_ID, token(shieldWin, A_ID), List.of("none/shield/1")));
        assertEquals(new Settlement(shieldWin.view(A_ID).roundId(), List.of(
                new Settlement.Entry(A.seatId(), A_ID, WIN, 0),
                new Settlement.Entry(B.seatId(), B_ID, LOSS, 5),
                new Settlement.Entry(C.seatId(), C_ID, LOSS, 5))), shieldWin.view(WATCHER).settlement().orElseThrow());

        // 场景 D：叠加惩罚时用最后一张万能摸四直接收尾，无需选色且不向对手追加惩罚。
        var wildFourWin = deal(
                List.of(A, B),
                List.of(
                        List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/5/1", "red/5/2", "none/wild_draw_four/1"),
                        List.of("red/8/1", "red/draw_two/1", "blue/0/1", "blue/1/1", "blue/2/1", "blue/3/1", "blue/4/1")),
                List.of("red/9/1"), A.seatId(), List.of());

        assertEquals(new Reply(true, false),
                wildFourWin.play(A_ID, token(wildFourWin, A_ID), List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1")));
        assertEquals(new Reply(true, false), wildFourWin.play(B_ID, token(wildFourWin, B_ID), List.of("red/8/1")));
        assertEquals(new Reply(true, true),
                wildFourWin.play(A_ID, token(wildFourWin, A_ID), List.of("red/5/1", "red/5/2")));
        assertEquals(new Reply(true, false), wildFourWin.play(B_ID, token(wildFourWin, B_ID), List.of("red/draw_two/1")));
        assertEquals(new Reply(true, false), wildFourWin.play(A_ID, token(wildFourWin, A_ID), List.of("none/wild_draw_four/1")));
        assertEquals(new Settlement(wildFourWin.view(A_ID).roundId(), List.of(
                new Settlement.Entry(A.seatId(), A_ID, WIN, 0),
                new Settlement.Entry(B.seatId(), B_ID, LOSS, 5))), wildFourWin.view(WATCHER).settlement().orElseThrow());
    }

    @Test
    public void openingColorlessReshuffleAndColoredActionOpeningsViaPublicView() {
        var aHand = List.of("red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1", "red/5/1", "red/reverse/2");
        var bHand = List.of("blue/0/1", "blue/1/1", "blue/2/1", "blue/3/1", "blue/4/1", "blue/5/1", "red/6/1");

        // 无色首翻（连续无色牌）全部洗回重翻，直到翻出有色牌；牌堆剩余固定 109 张。
        var colorless = deal(List.of(A, B), List.of(aHand, bHand),
                List.of("none/wild/1", "none/shield/1", "none/lightning/1"), A.seatId(), List.of());
        assertNotEquals(NONE, table(colorless).top().color());
        assertEquals(109, table(colorless).stockSize());
        assertEquals(A.seatId(), table(colorless).actingSeat());

        // 彩色反转首翻：双人改变初始方向但不赠送额外行动。
        var rev = deal(List.of(A, B), List.of(aHand, bHand), List.of("red/reverse/1"), A.seatId(), List.of());
        assertFalse(table(rev).clockwise());
        assertEquals(A.seatId(), table(rev).actingSeat());
        assertEquals(Set.of(PLAY, DRAW), decision(rev, A_ID).actions());

        // 彩色跳过首翻：随机先手被跳过，由下家直接行动。
        var skip = deal(List.of(A, B), List.of(aHand, bHand), List.of("red/skip/1"), A.seatId(), List.of());
        finish(skip);
        assertEquals(B.seatId(), table(skip).actingSeat());
        assertTrue(skip.view(A_ID).personal().orElseThrow().decision().isEmpty());

        // 彩色摸二首翻：先手响应 +2，可用同色反转反制。
        var drawTwo = deal(List.of(A, B), List.of(aHand, bHand), List.of("red/draw_two/1"), A.seatId(), List.of());
        assertEquals(A.seatId(), table(drawTwo).actingSeat());
        assertEquals(2, table(drawTwo).penalty());
        assertEquals(Set.of(PLAY, ACCEPT_PENALTY), decision(drawTwo, A_ID).actions());
        assertEquals(List.of("red/reverse/2"), decision(drawTwo, A_ID).playable().stream().map(Card::id).toList());

        // 同色清空首翻：仅作为匹配起点，不丢弃先手同色数字牌。
        var clear = deal(List.of(A, B), List.of(aHand, bHand), List.of("red/clear_color/1"), A.seatId(), List.of());
        assertEquals(7, clear.view(A_ID).personal().orElseThrow().hand().size());
        assertEquals(new TableColors(RED, RED), table(clear).colors());
    }

    @Test
    public void allDecisionTimeoutsAndMajorityColorSelectionViaPublicApi() {
        var game = deal(
                List.of(A, B),
                List.of(
                        List.of("red/reverse/1", "none/wild_draw_four/1", "blue/1/1", "blue/2/1", "blue/3/1", "none/lightning/1", "red/5/1"),
                        List.of("none/shield/1", "green/1/1", "green/2/1", "green/3/1", "green/4/1", "green/5/1", "green/6/1")),
                List.of("red/9/1", "red/0/1", "red/1/1", "yellow/1/1", "yellow/2/1", "yellow/3/1",
                        "yellow/4/1", "yellow/5/1", "yellow/6/1", "yellow/7/1"),
                A.seatId(), List.of(BLUE, BLUE));

        // 1. 正常出牌 30s 超时：摸 1 张结束（不进入 KEEP）。
        var stale = token(game, A_ID);
        assertEquals(30_000L, table(game).remainingMillis());
        now += 30_000L;
        assertEquals(new Reply(false, false), game.act(A_ID, stale, DRAW));
        assertTrue(game.tick());
        assertEquals(8, game.view(A_ID).personal().orElseThrow().hand().size());
        finish(game);
        assertEquals(B.seatId(), table(game).actingSeat());

        // 2. 即使摸到能出的红 1，也立即开启 A 的正常窗口。
        assertEquals(new Reply(true, false), game.act(B_ID, token(game, B_ID), DRAW));
        assertEquals(30_000L, table(game).remainingMillis());
        assertEquals(8, game.view(B_ID).personal().orElseThrow().hand().size());
        assertEquals(A.seatId(), table(game).actingSeat());

        // 3. 双人反转奖励 10s 超时：自动放弃，不摸牌。
        assertEquals(new Reply(true, false), game.play(A_ID, token(game, A_ID), List.of("red/reverse/1")));
        assertEquals(Set.of(PLAY, PASS_BONUS), decision(game, A_ID).actions());
        assertEquals(10_000L, table(game).remainingMillis());
        now += 10_000L;
        assertTrue(game.tick());
        assertEquals(7, game.view(A_ID).personal().orElseThrow().hand().size());
        assertEquals(B.seatId(), table(game).actingSeat());

        // B 打出红 1 交回给 A。
        assertEquals(new Reply(true, false), game.play(B_ID, token(game, B_ID), List.of("red/1/1")));

        // 4. 万能摸四选色 10s 超时：A 手中蓝 3 张 > 红 2 张，自动选蓝并向 B 施加 +4。
        assertEquals(new Reply(true, false), game.play(A_ID, token(game, A_ID), List.of("none/wild_draw_four/1")));
        assertEquals(10_000L, table(game).remainingMillis());
        now += 10_000L;
        assertTrue(game.tick());
        assertEquals(new TableColors(BLUE, BLUE), table(game).colors());
        assertEquals(4, table(game).penalty());
        assertEquals(B.seatId(), table(game).actingSeat());

        // 5. 普通惩罚有护盾 15s 超时：接受 +4，保留护盾不消耗。
        assertEquals(15_000L, table(game).remainingMillis());
        now += 15_000L;
        assertTrue(game.tick());
        assertEquals(11, game.view(B_ID).personal().orElseThrow().hand().size());
        assertTrue(game.view(B_ID).personal().orElseThrow().hand().stream()
                .anyMatch(c -> c.id().equals("none/shield/1")));
        finish(game);
        assertEquals(A.seatId(), table(game).actingSeat());

        // 6. 闪电命中且有护盾 10s 超时：接受闪电罚摸 2 张，保留护盾并继续正常回合（30s）。
        assertEquals(new Reply(true, false), game.play(A_ID, token(game, A_ID), List.of("none/lightning/1")));
        assertTrue(table(game).lightningHit());
        finish(game);
        assertEquals(10_000L, table(game).remainingMillis());
        now += 10_000L;
        assertTrue(game.tick());
        assertEquals(13, game.view(B_ID).personal().orElseThrow().hand().size());
        assertFalse(table(game).lightningHit());
        assertEquals(B.seatId(), table(game).actingSeat());
        finish(game);
        assertEquals(30_000L, table(game).remainingMillis());

        // 7. 无解的普通惩罚和闪电分别开放独立的自动窗口。
        var undefended = deal(
                List.of(A, B),
                List.of(
                        List.of("red/draw_two/1", "none/lightning/1", "red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1"),
                        List.of("green/0/1", "green/1/1", "green/2/1", "green/3/1", "green/4/1", "green/5/1", "green/6/1")),
                List.of("red/9/1", "yellow/0/1", "yellow/1/1", "yellow/2/1", "yellow/3/1"),
                A.seatId(), List.of(RED));

        var oldToken = token(undefended, A_ID);
        assertEquals(new Reply(true, false), undefended.play(A_ID, oldToken, List.of("red/draw_two/1")));
        finish(undefended);
        assertEquals(30_000L, table(undefended).remainingMillis());
        assertTrue(undefended.view(B_ID).personal().orElseThrow().decision().isEmpty());
        assertEquals(oldToken.number() + 2, token(undefended, A_ID).number());
        assertFalse(undefended.play(A_ID, oldToken, List.of("red/0/1")).accepted());
        assertFalse(undefended.act(B_ID, oldToken, ACCEPT_PENALTY).accepted());
        now += 2_000L;
        assertFalse(undefended.tick());
        assertEquals(9, undefended.view(B_ID).personal().orElseThrow().hand().size());
        assertEquals(A.seatId(), table(undefended).actingSeat());

        assertEquals(new Reply(true, false), undefended.play(A_ID, token(undefended, A_ID), List.of("none/lightning/1")));
        finish(undefended);
        assertEquals(30_000L, table(undefended).remainingMillis());
        assertEquals(Set.of(PLAY, DRAW), decision(undefended, B_ID).actions());
        assertFalse(undefended.act(B_ID, token(undefended, B_ID), ACCEPT_LIGHTNING).accepted());
        now += 2_000L;
        assertFalse(undefended.tick());
        assertEquals(11, undefended.view(B_ID).personal().orElseThrow().hand().size());
        assertEquals(B.seatId(), table(undefended).actingSeat());
    }

    private ColorCardsGame deal(List<Member> members, List<List<String>> hands, List<String> afterDeal,
                                int firstSeat, List<CardColor> strikes) {
        assertEquals(members.size(), hands.size());
        List<String> order = new ArrayList<>(StandardDeck.CURRENT.contents().size());
        Set<String> seen = new HashSet<>();
        for (int round = 0; round < 7; round++) {
            for (List<String> hand : hands) {
                assertEquals(7, hand.size());
                addUnique(order, seen, hand.get(round));
            }
        }
        for (String id : afterDeal) addUnique(order, seen, id);
        for (Card card : StandardDeck.CURRENT.contents()) {
            if (seen.add(card.id())) order.add(card.id());
        }
        List<Integer> seats = members.stream().map(Member::seatId).toList();
        var random = RoundRandom.scripted(42L, seats, order, firstSeat, strikes, StandardDeck.CURRENT);
        var game = ColorCardsGame.start(members, random, () -> now);
        now += 2_000L;
        assertTrue(game.tick());
        return game;
    }

    private static void addUnique(List<String> order, Set<String> seen, String id) {
        if (!seen.add(id)) throw new IllegalArgumentException("Duplicate card id in fixture: " + id);
        order.add(id);
    }

    private void finish(ColorCardsGame... games) {
        for (int i = 0; i < 10; i++) {
            var table = table(games[0]);
            var open = games[0].exportSnapshot().openDecision().orElseThrow();
            boolean auto = open.timeoutKind().startsWith("auto_");
            if (table.timer().hasDecision() && !auto) return;
            now += (auto ? Math.min(3000, open.durationMillis()) : open.durationMillis()) - open.elapsedMillis();
            for (var game : games) assertTrue(game.tick());
        }
        fail("No actionable decision");
    }

    private static ColorCardsView.Table table(ColorCardsGame game) {
        return game.view(WATCHER).table().orElseThrow();
    }

    private static Decision decision(ColorCardsGame game, UUID player) {
        return game.view(player).personal().orElseThrow().decision().orElseThrow();
    }

    private static Token token(ColorCardsGame game, UUID player) {
        return decision(game, player).token();
    }
}
