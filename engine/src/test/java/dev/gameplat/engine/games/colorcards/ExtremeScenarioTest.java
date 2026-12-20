package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.ColorCardsRound.Result;
import dev.gameplat.engine.games.colorcards.RoundGuard.LimitExceededException;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.CardEffect;
import dev.gameplat.engine.games.colorcards.event.LightningEffect;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.rules.SinglePlay;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView;
import dev.gameplat.engine.games.colorcards.view.Settlement;
import dev.gameplat.engine.room.GameRoom.Member;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

import static dev.gameplat.engine.games.colorcards.ColorCardsRound.Result.*;
import static dev.gameplat.engine.games.colorcards.RoundFixture.*;
import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

/** 4A.3.2：极端场景（牌堆耗尽多轮回收、长反制链、闪电+普通封顶交叠、摸空僵局与疑似循环步数/超时保护）。 */
public class ExtremeScenarioTest {
    private static final UUID ROUND_ID = new UUID(4, 32);

    @Test
    public void repeatedStockExhaustionAndRecyclesPreserveOwnershipAndWaiveShortfall() {
        var seats = new RoundSeats(List.of(A, B));
        var round = scriptedTimed(() -> 0L, List.of(A, B), List.of(
                "red/clear_color/1", "red/0/1",
                "red/1/1", "red/2/1",
                "red/3/1", "red/4/1",
                "red/5/1", "red/6/1",
                "none/wild_draw_four/1", "none/wild_draw_four/2",
                "none/wild_draw_four/3", "none/lightning/1",
                "red/7/1", "red/8/1"), "red/9/1", List.of(RED));
        var guard = new RoundGuard(ROUND_ID, seats, round, 400, 5_000L);
        guard.verifyState();

        // A 先打出红清空牌，把手中全部红数字牌送入弃牌区，再由双方交替摸光牌堆并触发多轮回收。
        assertEquals(PLAYED, play(round, A, "red/clear_color/1"));
        guard.step("A clear red");
        assertEquals(EFFECT_PENDING, play(round, B, "none/lightning/1"));
        guard.step("B place lightning (hits A)");
        assertEquals(ACCEPTED, round.acceptLightning(A.playerId(), round.current().orElseThrow()));
        guard.step("A accept lightning (bolt recycled to discards)");

        // 摸光初始 105 张剩余牌堆，触发第一次回收（包含清空弃牌与已消失的闪电），继续摸空直到彻底无牌可摸。
        int drawRounds = 0;
        int recycles = 0;
        int prevStock = round.stockSize();
        while (round.canDraw()) {
            Member actor = currentMember(round, List.of(A, B));
            Result r = round.draw(actor.playerId(), round.current().orElseThrow());
            assertEquals(KEPT, r);
            if (round.stockSize() > prevStock) recycles++;
            prevStock = round.stockSize();
            drawRounds++;
            guard.step("draw#" + drawRounds);
        }
        assertTrue("Expected at least one full recycle during exhaustion", recycles >= 1);
        assertEquals(0, round.stockSize());
        assertFalse(round.canDraw());

        // 再执行 5 轮「出牌产出弃牌 -> 立刻摸光回收 -> 牌堆归零」，持续验证 122 张牌唯一归属。
        for (int cycle = 0; cycle < 5; cycle++) {
            Member actor = currentMember(round, List.of(A, B));
            Card chosen = firstNonFinishingPlayable(round, actor.seatId());
            assertNotNull("Expected playable card in cycle " + cycle, chosen);
            playSingleAndChooseRedIfWild(round, actor, chosen, guard, "cycle" + cycle + "-play");
            // 若产生普通惩罚则接受以消耗并继续回收，若可摸则再次摸空。
            if (round.response() == PenaltyResponse.ORDINARY) {
                Member target = currentMember(round, List.of(A, B));
                assertEquals(ACCEPTED, round.acceptPenalty(target.playerId(), round.current().orElseThrow()));
                guard.step("cycle" + cycle + "-acceptPenalty");
            }
            while (round.canDraw()) {
                Member drawer = currentMember(round, List.of(A, B));
                Result r = round.draw(drawer.playerId(), round.current().orElseThrow());
                assertEquals(KEPT, r);
                guard.step("cycle" + cycle + "-exhaust");
            }
            assertEquals(0, round.stockSize());
        }

        // 最后在牌堆彻底为空时触发 +12 封顶惩罚（3 张摸四交替叠加），验证余牌不足免除且状态完整。
        Member starter = currentMember(round, List.of(A, B));
        Member other = starter == A ? B : A;
        String f1 = findKindInHand(round, starter.seatId(), CardKind.WILD_DRAW_FOUR);
        String f2 = findKindInHand(round, other.seatId(), CardKind.WILD_DRAW_FOUR);
        String f3 = findOtherKindInHand(round, starter.seatId(), CardKind.WILD_DRAW_FOUR, f1);
        assertEquals(EFFECT_PENDING, play(round, starter, f1));
        guard.step("stack +4");
        assertEquals(EFFECT_PENDING, round.chooseColor(starter.playerId(), round.current().orElseThrow(), RED));
        guard.step("choose red +4");
        assertEquals(EFFECT_PENDING, play(round, other, f2));
        guard.step("stack +8");
        assertEquals(EFFECT_PENDING, round.chooseColor(other.playerId(), round.current().orElseThrow(), RED));
        guard.step("choose red +8");
        assertEquals(EFFECT_PENDING, play(round, starter, f3));
        guard.step("stack +12");
        assertEquals(EFFECT_PENDING, round.chooseColor(starter.playerId(), round.current().orElseThrow(), RED));
        guard.step("choose red +12");
        assertEquals(12, round.penaltyAmount());

        // 弃牌区此时只有 3 张旧顶牌，接受 +12 时最多只能摸到 3 张，其余 9 张免除。
        int beforeHand = round.handSize(other.seatId());
        var events = new ArrayList<PublicAction.Event>();
        assertEquals(ACCEPTED, round.collect(events, () ->
                round.acceptPenalty(other.playerId(), round.current().orElseThrow())));
        assertEquals(List.of(new CardEffect.PenaltyAccepted(other.seatId(), 12),
                new PublicAction.Recycled(3), new PublicAction.Drew(other.seatId(), 3)), events);
        guard.step("accept +12 with shortfall waiver");
        assertEquals(beforeHand + 3, round.handSize(other.seatId()));
        assertEquals(0, round.penaltyAmount());
        assertEquals(0, round.stockSize());
        assertFalse(round.canDraw());
        assertEquals(starter.seatId(), round.current().orElseThrow().seat());
    }

    @Test
    public void longCappedCounterChainConvergesWithinStepLimitWithoutDeadlock() {
        // 4 人局（顺时针顺序：A -> B -> D -> C，遵循 RoundFixture 椅位 0,1,2,3）：
        // 叠满 +12 后连续使用同色反转、同色跳过长链传递，最终被迫接受 +12 并验证全过程受控。
        var members = List.of(A, B, D, C);
        var seats = new RoundSeats(members);
        var round = deal(members, List.of(
                List.of("red/draw_two/1", "green/reverse/1", "green/draw_two/1", "blue/0/1", "blue/1/1", "blue/2/1", "blue/3/1"),
                List.of("blue/draw_two/1", "green/skip/1", "green/reverse/2", "yellow/0/1", "yellow/1/1", "yellow/2/1", "yellow/3/1"),
                List.of("none/wild_draw_four/1", "green/skip/2", "yellow/4/1", "yellow/5/1", "yellow/6/1", "yellow/7/1", "yellow/8/1"),
                List.of("none/wild_draw_four/2", "none/wild_draw_four/3", "red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1")),
                List.of("red/9/1"), A.seatId(), List.of(), () -> 0L);
        var guard = new RoundGuard(ROUND_ID, seats, round, 40, 5_000L);
        guard.verifyState();

        // 1. 混叠至 +12 封顶：A(+2) -> B(+4) -> D(+8 选绿) -> C(+12 选绿) -> 轮到 A 面对 +12。
        assertEquals(EFFECT_PENDING, play(round, A, "red/draw_two/1"));
        guard.step("A +2");
        assertEquals(EFFECT_PENDING, play(round, B, "blue/draw_two/1"));
        guard.step("B +4");
        assertEquals(EFFECT_PENDING, play(round, D, "none/wild_draw_four/1"));
        guard.step("D +8 play");
        assertEquals(EFFECT_PENDING, round.chooseColor(D.playerId(), round.current().orElseThrow(), GREEN));
        guard.step("D +8 green");
        assertEquals(EFFECT_PENDING, play(round, C, "none/wild_draw_four/2"));
        guard.step("C +12 play");
        assertEquals(EFFECT_PENDING, round.chooseColor(C.playerId(), round.current().orElseThrow(), GREEN));
        guard.step("C +12 green");

        // 封顶后 A 无法再叠加 green/draw_two/1，拒绝后状态不变。
        assertEquals(12, round.penaltyAmount());
        assertEquals(A.seatId(), round.current().orElseThrow().seat());
        assertEquals(REJECTED, play(round, A, "green/draw_two/1"));
        guard.verifyState();

        // 2. 连续 4 步同色反制长链：
        // A 绿反转（逆时针）-> C? 不，顺时针是 A->B->D->C，所以 A 反转后传回 C！
        // 为让 C 也能继续或由 B/D 接力：让 A 反转给 C，C 手中无绿反制？上面给 B 和 D 配了绿跳过和绿反转。
        // 顺时针 A->B->D->C，A 打绿反转 -> 逆时针 -> 下家是 C；若让 C 改持 green/skip/2，则 C 顺逆向传给 D，D 持 green/reverse/2 反弹回 C? 不，C/D/B/A 全接力！
        // 验证：A 绿反转(逆) -> C(无绿反制，但有 wild_draw_four/3 已封顶不可叠！) -> 检验封顶拒绝摸四 -> C 接受 +12！
        assertEquals(EFFECT_PENDING, play(round, A, "green/reverse/1"));
        guard.step("A reverse +12 -> C");
        assertFalse(round.clockwise());
        assertEquals(C.seatId(), round.current().orElseThrow().seat());
        assertEquals(REJECTED, play(round, C, "none/wild_draw_four/3"));
        assertTrue(round.responseCards(C.seatId()).isEmpty());
        assertEquals(ACCEPTED, round.acceptPenalty(C.playerId(), round.current().orElseThrow()));
        guard.step("C accepts +12");
        assertEquals(18, round.handSize(C.seatId()));
        assertEquals(0, round.penaltyAmount());
        assertEquals(D.seatId(), round.current().orElseThrow().seat());
        assertFalse(round.clockwise());

        // 3. 另测 4 席全员用完绿反转×2 + 绿跳过×2 的 4 连传（全在 +12 封顶下）：
        var chain = deal(members, List.of(
                List.of("red/draw_two/1", "green/reverse/1", "blue/0/1", "blue/1/1", "blue/2/1", "blue/3/1", "green/4/1"),
                List.of("blue/draw_two/1", "green/skip/1", "yellow/0/1", "yellow/1/1", "yellow/2/1", "yellow/3/1", "yellow/4/1"),
                List.of("none/wild_draw_four/1", "green/reverse/2", "yellow/5/1", "yellow/6/1", "yellow/7/1", "yellow/8/1", "yellow/9/1"),
                List.of("none/wild_draw_four/2", "green/skip/2", "red/0/1", "red/1/1", "red/2/1", "red/3/1", "red/4/1")),
                List.of("red/9/1"), A.seatId(), List.of(), () -> 0L);
        var chainGuard = new RoundGuard(ROUND_ID, seats, chain, 40, 5_000L);
        play(chain, A, "red/draw_two/1");
        chainGuard.step("A +2");
        play(chain, B, "blue/draw_two/1");
        chainGuard.step("B +4");
        play(chain, D, "none/wild_draw_four/1");
        chain.chooseColor(D.playerId(), chain.current().orElseThrow(), GREEN);
        chainGuard.step("D +8 green");
        play(chain, C, "none/wild_draw_four/2");
        chain.chooseColor(C.playerId(), chain.current().orElseThrow(), GREEN);
        chainGuard.step("C +12 green");

        // +12 封顶 4 连反制：A 绿反转(逆)->C -> C 绿跳过(逆)->D -> D 绿反转(顺)->C(无解接受? 不，D 顺时针下家是 C，C 接受；或让 D 持跳过、B 持反转)
        assertEquals(EFFECT_PENDING, play(chain, A, "green/reverse/1"));
        chainGuard.step("A green reverse -> C");
        assertEquals(C.seatId(), chain.current().orElseThrow().seat());
        assertEquals(EFFECT_PENDING, play(chain, C, "green/skip/2"));
        chainGuard.step("C green skip -> D");
        assertEquals(D.seatId(), chain.current().orElseThrow().seat());
        assertEquals(EFFECT_PENDING, play(chain, D, "green/reverse/2"));
        chainGuard.step("D green reverse -> C");
        assertTrue(chain.clockwise());
        assertEquals(C.seatId(), chain.current().orElseThrow().seat());
        assertEquals(ACCEPTED, chain.acceptPenalty(C.playerId(), chain.current().orElseThrow()));
        chainGuard.step("C accepts +12 after 4-step chain");
        assertEquals(17, chain.handSize(C.seatId()));
        assertEquals(A.seatId(), chain.current().orElseThrow().seat());
    }

    @Test
    public void maxPowerLightningAndCappedPenaltyOverlapWithImmediateCounterAndDoubleShield() {
        // 场景 A：闪电 6 次未命中封顶至威力 8，同时普通惩罚叠加至 +12 封顶并在 C 同回合交叠；
        // C 先接受 +8 闪电，从 8 张闪电罚牌中摸到 green/reverse/1，立刻反弹 +12 回给 B！
        var members = List.of(A, B, C);
        var seats = new RoundSeats(members);
        var overlap = deal(members, List.of(
                List.of("none/lightning/1", "none/wild_draw_four/1", "red/0/1", "red/1/1", "red/2/1", "red/3/1", "green/4/1"),
                List.of("red/5/1", "red/draw_two/1", "none/wild_draw_four/2", "yellow/0/1", "yellow/1/1", "yellow/2/1", "yellow/3/1"),
                List.of("red/6/1", "blue/draw_two/1", "yellow/4/1", "yellow/5/1", "yellow/6/1", "yellow/7/1", "yellow/8/1")),
                List.of("red/9/1",
                        "green/reverse/1", "blue/0/1", "blue/1/1", "blue/2/1",
                        "blue/3/1", "blue/4/1", "blue/5/1", "blue/6/1"),
                A.seatId(),
                // B(3), C(4), A(5), B(6), C(7), A(8), B(8), C(命中 GREEN!)；前 7 次用 YELLOW 避开红/蓝/绿桌面色。
                List.of(YELLOW, YELLOW, YELLOW, YELLOW, YELLOW, YELLOW, YELLOW, GREEN), () -> 0L);
        var og = new RoundGuard(ROUND_ID, seats, overlap, 50, 5_000L);
        og.verifyState();
        play(overlap, A, "none/lightning/1"); // -> B miss(3)
        og.step("A bolt");
        play(overlap, B, "red/5/1"); // -> C miss(4)
        og.step("B red5");
        play(overlap, C, "red/6/1"); // -> A miss(5)
        og.step("C red6");
        play(overlap, A, "red/0/1"); // -> B miss(6)
        og.step("A red0");
        // B(+2) -> C miss(7) -> C(+4) -> A miss(8) -> A(+8 选红) -> B miss(8) -> B(+12 选绿) -> C 命中 GREEN!
        play(overlap, B, "red/draw_two/1");
        og.step("B +2");
        play(overlap, C, "blue/draw_two/1");
        og.step("C +4");
        play(overlap, A, "none/wild_draw_four/1");
        overlap.chooseColor(A.playerId(), overlap.current().orElseThrow(), RED);
        og.step("A +8 red");
        play(overlap, B, "none/wild_draw_four/2");
        overlap.chooseColor(B.playerId(), overlap.current().orElseThrow(), GREEN);
        og.step("B +12 green -> C hit +8 & +12");

        // 验证极限交叠状态：C 同时面临 +8 闪电命中与 +12 普通惩罚，优先处理闪电。
        assertEquals(C.seatId(), overlap.current().orElseThrow().seat());
        assertEquals(8, overlap.lightningPower());
        assertEquals(12, overlap.penaltyAmount());
        assertEquals(PenaltyResponse.LIGHTNING, overlap.response());
        assertTrue(overlap.responseCards(C.seatId()).isEmpty());

        // C 接受 +8 闪电罚摸，立刻抽到 green/reverse/1，并在普通惩罚阶段立即反弹 +12 回给 B！
        int cBefore = overlap.handSize(C.seatId());
        assertEquals(ACCEPTED, overlap.acceptLightning(C.playerId(), overlap.current().orElseThrow()));
        og.step("C accepts +8 lightning");
        assertEquals(cBefore + 8, overlap.handSize(C.seatId()));
        assertEquals(0, overlap.lightningPower());
        assertEquals(PenaltyResponse.ORDINARY, overlap.response());
        assertEquals(List.of("green/reverse/1"), overlap.responseCards(C.seatId()).stream().map(Card::id).toList());

        assertEquals(EFFECT_PENDING, play(overlap, C, "green/reverse/1"));
        og.step("C counters +12 with newly drawn green/reverse/1");
        assertFalse(overlap.clockwise());
        assertEquals(B.seatId(), overlap.current().orElseThrow().seat());
        assertEquals(12, overlap.penaltyAmount());
        int bBefore = overlap.handSize(B.seatId());
        assertEquals(ACCEPTED, overlap.acceptPenalty(B.playerId(), overlap.current().orElseThrow()));
        og.step("B accepts reflected +12");
        assertEquals(bBefore + 12, overlap.handSize(B.seatId()));
        assertEquals(A.seatId(), overlap.current().orElseThrow().seat());

        // 场景 B：双护盾分别抵消 +8 闪电与 +12 普通惩罚，颜色保持绿色不变。
        var doubleShield = deal(members, List.of(
                List.of("none/lightning/1", "none/wild_draw_four/1", "red/0/1", "red/1/1", "red/2/1", "red/3/1", "green/4/1"),
                List.of("red/5/1", "red/draw_two/1", "none/wild_draw_four/2", "yellow/0/1", "yellow/1/1", "yellow/2/1", "yellow/3/1"),
                List.of("red/6/1", "blue/draw_two/1", "none/shield/1", "none/shield/2", "yellow/6/1", "yellow/7/1", "yellow/8/1")),
                List.of("red/9/1"), A.seatId(),
                List.of(YELLOW, YELLOW, YELLOW, YELLOW, YELLOW, YELLOW, YELLOW, GREEN), () -> 0L);
        var dsg = new RoundGuard(ROUND_ID, seats, doubleShield, 50, 5_000L);
        play(doubleShield, A, "none/lightning/1");
        play(doubleShield, B, "red/5/1");
        play(doubleShield, C, "red/6/1");
        play(doubleShield, A, "red/0/1");
        play(doubleShield, B, "red/draw_two/1");
        play(doubleShield, C, "blue/draw_two/1");
        play(doubleShield, A, "none/wild_draw_four/1");
        doubleShield.chooseColor(A.playerId(), doubleShield.current().orElseThrow(), RED);
        play(doubleShield, B, "none/wild_draw_four/2");
        doubleShield.chooseColor(B.playerId(), doubleShield.current().orElseThrow(), GREEN);
        dsg.step("double shield setup (+8 & +12)");

        assertEquals(PLAYED, play(doubleShield, C, "none/shield/1"));
        dsg.step("C shield#1 cancels +8 lightning");
        assertEquals(0, doubleShield.lightningPower());
        assertEquals(12, doubleShield.penaltyAmount());
        assertEquals(PenaltyResponse.ORDINARY, doubleShield.response());
        assertEquals(PLAYED, play(doubleShield, C, "none/shield/2"));
        dsg.step("C shield#2 cancels +12 penalty");
        assertEquals(0, doubleShield.penaltyAmount());
        assertEquals(GREEN, doubleShield.colors().current());
        assertEquals(A.seatId(), doubleShield.current().orElseThrow().seat());
    }

    @Test
    public void emptyStockLightningHitRecyclesBoltAndBreaksBlockedPass() {
        // 4 人局（顺时针 A -> B -> D -> C，先手 A）：摸空 93 张牌堆后刚好轮到 B；A(31张) 与 B(除闪电外29张) 均无绿/0/无色牌。
        // B 放闪电 -> D 借自由接色出 green/0/1 -> C 摸走唯一旧顶牌使牌堆与弃牌堆同时归零 ->
        // A 无牌可出也无牌可摸被自动跳过（闪电未中升至 5）-> 推进到 B 时闪电命中 GREEN ->
        // B 余牌为 0 免除罚摸，闪电回收进弃牌堆使 canDraw() 立即恢复，B 摸回闪电打破摸空僵局！
        var members = List.of(A, B, D, C);
        var seats = new RoundSeats(members);
        var all = new ArrayList<>(StandardDeck.cards());
        Card opening = take(all, "red/9/1");
        Card bolt = take(all, "none/lightning/1");
        Card greenZero = take(all, "green/0/1");
        // 非绿、非 0、非无色共 74 张，取 60 张分给 A(31) 和 B(29)。
        List<Card> blockedPool = all.stream()
                .filter(c -> c.color() != GREEN && c.color() != NONE && c.number() != 0)
                .limit(60).toList();
        assertEquals(60, blockedPool.size());
        all.removeAll(blockedPool);
        List<Card> aCards = new ArrayList<>(blockedPool.subList(0, 31)); // 31 张
        List<Card> bCards = new ArrayList<>();
        bCards.add(bolt);
        bCards.addAll(blockedPool.subList(31, 60)); // 30 张
        List<Card> dCards = new ArrayList<>();
        dCards.add(greenZero);
        dCards.addAll(all.subList(0, 29)); // 30 张
        List<Card> cCards = new ArrayList<>(all.subList(29, all.size())); // 30 张
        assertEquals(122, aCards.size() + bCards.size() + dCards.size() + cCards.size() + 1);

        // 先手 A，按 A -> B -> D -> C 轮流发 7 张（28 张），第 29 张为首翻，随后 93 张按 A, B, D, C 摸光。
        List<String> order = new ArrayList<>(122);
        for (int i = 0; i < 7; i++) {
            order.add(aCards.get(i).id());
            order.add(bCards.get(i).id());
            order.add(dCards.get(i).id());
            order.add(cCards.get(i).id());
        }
        order.add(opening.id());
        int ai = 7, bi = 7, di = 7, ci = 7;
        for (int draw = 0; draw < 93; draw++) {
            switch (draw % 4) {
                case 0 -> order.add(aCards.get(ai++).id());
                case 1 -> order.add(bCards.get(bi++).id());
                case 2 -> order.add(dCards.get(di++).id());
                default -> order.add(cCards.get(ci++).id());
            }
        }
        assertEquals(aCards.size(), ai);
        assertEquals(bCards.size(), bi);
        assertEquals(dCards.size(), di);
        assertEquals(cCards.size(), ci);

        // 闪电判定：D(YELLOW!=RED -> 3), C(YELLOW!=GREEN -> 4), A(YELLOW!=GREEN -> 5 并自动跳过 A), B(GREEN==GREEN 命中!)
        var random = RoundRandom.scripted(77L, seats.clockwise(), order, A.seatId(),
                List.of(YELLOW, YELLOW, YELLOW, GREEN));
        var round = RoundFixture.prepared(ROUND_ID, seats, random, () -> 0L);
        var guard = new RoundGuard(ROUND_ID, seats, round, 200, 5_000L);
        guard.verifyState();

        for (int i = 0; round.stockSize() > 0; i++) {
            Member actor = currentMember(round, members);
            Result r = round.draw(actor.playerId(), round.current().orElseThrow());
            assertEquals(KEPT, r);
            guard.step("exhaust#" + i);
        }
        assertEquals(0, round.stockSize());
        assertFalse(round.canDraw());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());

        // B 放闪电（不替换红 9，弃牌堆仍空）-> D 未中(3) 借自由接色出 green/0/1（红 9 进弃牌堆）。
        assertEquals(PLAYED, play(round, B, bolt.id()));
        guard.step("B places bolt on empty stock");
        assertEquals(3, round.lightningPower());
        assertEquals(PLAYED, play(round, D, greenZero.id()));
        guard.step("D plays green/0/1");
        assertEquals(4, round.lightningPower());

        // C 摸走弃牌堆里唯一的 red/9/1 并保留，此时 stock=0、discards=0、A 和 B 均无合法出牌。
        assertEquals(C.seatId(), round.current().orElseThrow().seat());
        Result cDraw = round.draw(C.playerId(), round.current().orElseThrow());
        assertEquals(KEPT, cDraw);
        guard.step("C exhausts last discard -> A auto-skipped, B struck by lightning");

        // A 自动跳过（闪电未中升至 5），B 被闪电命中停住，未误判僵局。
        assertFalse(round.stalemate());
        assertEquals(B.seatId(), round.current().orElseThrow().seat());
        assertTrue(round.awaitingLightning());
        assertEquals(5, round.lightningPower());

        // 闪电罚摸时已无牌。闪电结算回收后，B 无合法牌，正常阶段自动摸回闪电。
        int bBefore = round.handSize(B.seatId());
        var events = new ArrayList<PublicAction.Event>();
        assertEquals(ACCEPTED, round.collect(events, () ->
                round.acceptLightning(B.playerId(), round.current().orElseThrow())));
        assertEquals(List.of(new LightningEffect.Accepted(B.seatId(), 5),
                new PublicAction.Recycled(1), new PublicAction.Drew(B.seatId(), 1)), events);
        guard.step("B accepts empty-stock lightning and automatically draws the recycled bolt");
        assertEquals(bBefore + 1, round.handSize(B.seatId()));
        assertEquals(0, round.lightningPower());
        assertFalse(round.canDraw());
        assertEquals(D.seatId(), round.current().orElseThrow().seat());
        assertEquals(bolt.id(), round.hand(B.seatId()).get(bBefore).id());
    }

    @Test
    public void stalemateBoundaryAndGuardDetectsSuspectedLoopWithoutAutoDraw() {
        // 1. 僵局判平边界：全体连续一轮无操作才判平，且结算全员记 DRAW；跳过与有决策均不判平。
        for (var members : List.of(List.of(A, B), List.of(A, B, C), List.of(A, B, C, D))) {
            var seats = new RoundSeats(members);
            var turns = new TurnOrder(seats, A.seatId());
            assertFalse(turns.seekDecision(() -> false, seat -> false, () -> {}));
            var seatViews = seats.clockwise().stream()
                    .map(s -> new ColorCardsView.Seat(s, seats.player(s), 4)).toList();
            var settlement = Settlement.finish(ROUND_ID, seatViews, OptionalInt.empty());
            assertTrue(settlement.entries().stream().allMatch(e -> e.outcome() == Settlement.Outcome.DRAW));
        }

        // 2. 疑似循环（空牌堆下双方反复 30s 超时）：引擎绝不自动判平，RoundGuard 触发 STEP_LIMIT 异常排查。
        long[] clock = {0L};
        var members = List.of(A, B);
        var seats = new RoundSeats(members);
        var round = scriptedTimed(() -> clock[0], members, List.of("red/0/1", "red/1/1"), "red/9/1", List.of());
        for (int i = 0; i < 107; i++) {
            Member actor = members.get(i % 2);
            Result r = round.draw(actor.playerId(), round.current().orElseThrow());
            assertEquals(KEPT, r);
        }
        assertFalse(round.canDraw());

        var stepGuard = new RoundGuard(ROUND_ID, seats, round, 12, 5_000L);
        LimitExceededException stepEx = assertThrows(LimitExceededException.class, () -> {
            while (!stepGuard.finished()) {
                clock[0] += 30_000L;
                assertTrue(round.tick());
                assertFalse("Repeated timeouts must never auto-stalemate", round.stalemate());
                stepGuard.step("timeout@" + clock[0]);
            }
        });
        assertEquals(LimitExceededException.Kind.STEP_LIMIT, stepEx.kind());
        assertEquals(12, stepEx.steps());
        assertTrue(stepEx.getMessage().contains("round=" + ROUND_ID));
        assertTrue(stepEx.getMessage().contains("tail="));
        assertFalse(round.stalemate());

        // 3. 墙钟超时保护（使用可控纳秒时钟，无真实 sleep）：超限时抛出 WALL_TIMEOUT 异常并保留诊断信息。
        long[] fakeNanos = {1_000_000_000L};
        var wallGuard = new RoundGuard(ROUND_ID, seats, round, 1_000, 50L, () -> fakeNanos[0]);
        LimitExceededException wallEx = assertThrows(LimitExceededException.class, () -> {
            clock[0] += 30_000L;
            assertTrue(round.tick());
            fakeNanos[0] += 51_000_000L;
            wallGuard.step("slow-step");
        });
        assertEquals(LimitExceededException.Kind.WALL_TIMEOUT, wallEx.kind());
        assertEquals(1, wallEx.steps());
        assertTrue(wallEx.getMessage().contains("elapsedMs=51"));
        assertFalse(round.stalemate());
    }

    private static ColorCardsRound deal(List<Member> members, List<List<String>> hands, List<String> afterDeal,
                                        int firstSeat, List<CardColor> strikes, LongSupplier clock) {
        var seats = new RoundSeats(members);
        List<String> order = new ArrayList<>(122);
        Set<String> seen = new HashSet<>();
        for (int r = 0; r < 7; r++) {
            for (List<String> hand : hands) {
                addUnique(order, seen, hand.get(r));
            }
        }
        for (String id : afterDeal) addUnique(order, seen, id);
        for (Card c : StandardDeck.cards()) {
            if (seen.add(c.id())) order.add(c.id());
        }
        var random = RoundRandom.scripted(42L, seats.clockwise(), order, firstSeat, strikes);
        return RoundFixture.prepared(ROUND_ID, seats, random, clock);
    }

    private static ColorCardsRound scriptedTimed(LongSupplier clock, List<Member> members, List<String> dealt,
                                                 String opening, List<CardColor> strikes) {
        var seats = new RoundSeats(members);
        int handSlots = members.size() * 7;
        List<String> order = new ArrayList<>(122);
        Set<String> seen = new HashSet<>(dealt);
        seen.add(opening);
        order.addAll(dealt);
        for (Card card : StandardDeck.cards()) {
            if (order.size() == handSlots) break;
            if (seen.add(card.id())) order.add(card.id());
        }
        order.add(opening);
        for (Card card : StandardDeck.cards()) {
            if (!order.contains(card.id())) order.add(card.id());
        }
        var random = RoundRandom.scripted(42L, seats.clockwise(), order, members.get(0).seatId(), strikes);
        return RoundFixture.prepared(ROUND_ID, seats, random, clock);
    }

    private static void addUnique(List<String> order, Set<String> seen, String id) {
        if (!seen.add(id)) throw new IllegalArgumentException("Duplicate id: " + id);
        order.add(id);
    }

    private static Card take(List<Card> cards, String id) {
        Card found = cards.stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
        cards.remove(found);
        return found;
    }

    private static Member currentMember(ColorCardsRound round, List<Member> members) {
        int seat = round.current().orElseThrow().seat();
        return members.stream().filter(m -> m.seatId() == seat).findFirst().orElseThrow();
    }

    private static Card firstNonFinishingPlayable(ColorCardsRound round, int seat) {
        List<Card> hand = round.hand(seat);
        assertTrue("Expected more than 1 card in hand", hand.size() > 1);
        return hand.stream()
                .filter(c -> c.kind() != CardKind.WILD_DRAW_FOUR && c.kind() != CardKind.LIGHTNING)
                .filter(c -> SinglePlay.matches(round.top(), round.colors(), c, round.lightningPower() > 0))
                .findFirst().orElse(null);
    }

    private static void playSingleAndChooseRedIfWild(ColorCardsRound round, Member actor, Card card,
                                                     RoundGuard guard, String tag) {
        Result r = play(round, actor, card.id());
        assertNotEquals(REJECTED, r);
        guard.step(tag + ":" + card.id());
        if (round.awaitingColor()) {
            assertNotEquals(REJECTED, round.chooseColor(actor.playerId(), round.current().orElseThrow(), RED));
            guard.step(tag + ":choose-red");
        }
        if (round.bonusAvailable()) {
            assertEquals(PASSED, round.passBonus(actor.playerId(), round.current().orElseThrow()));
            guard.step(tag + ":pass-bonus");
        }
    }

    private static String findKindInHand(ColorCardsRound round, int seat, CardKind kind) {
        return round.hand(seat).stream().filter(c -> c.kind() == kind).findFirst().orElseThrow().id();
    }

    private static String findOtherKindInHand(ColorCardsRound round, int seat, CardKind kind, String excludeId) {
        return round.hand(seat).stream()
                .filter(c -> c.kind() == kind && !c.id().equals(excludeId))
                .findFirst().orElseThrow().id();
    }
}
