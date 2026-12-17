package dev.gameplat.common.client.colorcards;

import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot;
import dev.gameplat.common.game.colorcards.network.ColorCardsSnapshot.SeatEntry;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Action;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Decision;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Table;
import dev.gameplat.engine.games.colorcards.ColorCardsView.Token;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.PlaySelection;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.After;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static dev.gameplat.engine.games.colorcards.card.CardColor.*;
import static org.junit.Assert.*;

public class CardHandLayoutTest {
    private static final ResourceLocation DIM = ResourceLocation.tryParse("minecraft:overworld");
    private static final UUID TABLE_ID = new UUID(30, 1);
    private static final UUID ROUND_ID = new UUID(30, 2);
    private static final UUID PLAYER = new UUID(0, 1);

    @After
    public void resetTextureCache() {
        CardTextures.clearCache();
    }

    @Test
    public void sortByColorOrdersDeterministicallyWithoutAlteringSelectionNumbers() {
        var hand = List.of(
                card("none/wild/1"), card("green/2/1"), card("red/5/2"),
                card("blue/reverse/1"), card("red/5/1"), card("yellow/0/1"));
        var sorted = CardHandLayout.sortByColor(hand);
        assertEquals(List.of("red/5/1", "red/5/2", "yellow/0/1", "blue/reverse/1", "green/2/1", "none/wild/1"),
                sorted.stream().map(Card::id).toList());

        var layout = CardHandLayout.compute(480, 270, hand,
                Map.of("none/wild/1", 1, "red/5/1", 2), Set.of("red/5/1", "none/wild/1"), 0);
        var redSlot = layout.slots().get(0);
        var wildSlot = layout.slots().get(5);
        assertEquals(2, redSlot.orderNumber());
        assertEquals(1, wildSlot.orderNumber());
        assertEquals(layout.baseY() - CardHandLayout.SELECTED_LIFT, redSlot.y());
        assertEquals(layout.baseY() - CardHandLayout.SELECTED_LIFT, wildSlot.y());
    }

    @Test
    public void overlapScrollAndRightToLeftHitTestMatchRenderedBounds() {
        var many = StandardDeck.cards().subList(0, 28);
        var layout = CardHandLayout.compute(320, 240, many,
                Map.of(CardHandLayout.sortByColor(many).get(2).id(), 1), Set.of(), 9999);
        assertTrue(layout.canScroll());
        assertEquals(layout.maxScroll(), layout.scrollOffset());
        // 相邻牌步进不小于最小可读步进。
        assertEquals(CardHandLayout.MIN_STEP, layout.slots().get(1).x() - layout.slots().get(0).x());

        // 零滚动时测试重叠区域自右向左优先命中上层牌。
        var startLayout = CardHandLayout.compute(320, 240, many, Map.of(), Set.of(), 0);
        var first = startLayout.slots().get(0);
        var second = startLayout.slots().get(1);
        int overlapX = second.x() + 2;
        int midY = first.y() + 10;
        assertEquals(second.card(), startLayout.hitTest(overlapX, midY).orElseThrow().card());
        // 仅属于第一张牌的左侧暴露区命中第一张牌。
        assertEquals(first.card(), startLayout.hitTest(first.x() + 2, midY).orElseThrow().card());
        // 视口之外不得命中。
        assertTrue(startLayout.hitTest(startLayout.viewportLeft() - 1, midY).isEmpty());
        assertTrue(startLayout.hitTest(startLayout.viewportRight(), midY).isEmpty());

        // 选中牌上移后的顶部露出区域仍精确命中该牌。
        var liftedCard = CardHandLayout.sortByColor(many).get(1);
        var liftedLayout = CardHandLayout.compute(320, 240, many, Map.of(liftedCard.id(), 1), Set.of(), 0);
        var liftedSlot = liftedLayout.slots().get(1);
        assertEquals(liftedCard, liftedLayout.hitTest(liftedSlot.x() + 4, liftedSlot.y() + 2).orElseThrow().card());
    }

    @Test
    public void handSelectionTracksOrderIncompleteStraightInvalidMidRemovalAndWindowReset() {
        var hand = List.of(card("red/5/1"), card("red/6/1"), card("red/7/1"), card("blue/5/1"), card("green/9/1"));
        var snap = normalSnapshot(1L, card("red/3/1"), hand,
                List.of(card("red/5/1"), card("red/6/1"), card("red/7/1")), true);
        var selection = new HandSelection();

        // 选红 5 -> 可单出，同时红 6、蓝 5 成为合法下一张候选。
        assertTrue(selection.toggle(snap, card("red/5/1")));
        var p1 = selection.evaluate(snap);
        assertTrue(p1.canSubmit());
        assertEquals(PlaySelection.Status.SINGLE, p1.status());
        assertTrue(p1.interactiveIds().contains("red/6/1"));
        assertTrue(p1.interactiveIds().contains("blue/5/1"));
        assertFalse(selection.toggle(snap, card("green/9/1")));

        // 继续选红 6 -> 顺子缺第三张（NEEDS_THIRD），保留选择但禁止提交，高亮红 7。
        assertTrue(selection.toggle(snap, card("red/6/1")));
        var p2 = selection.evaluate(snap);
        assertFalse(p2.canSubmit());
        assertEquals(PlaySelection.Status.NEEDS_THIRD, p2.status());
        assertEquals(Set.of("red/7/1"), p2.interactiveIds());

        // 补选红 7 -> 合法三张顺子，按序 1-2-3，末牌红 7。
        assertTrue(selection.toggle(snap, card("red/7/1")));
        var p3 = selection.evaluate(snap);
        assertTrue(p3.canSubmit());
        assertEquals(PlaySelection.Status.STRAIGHT, p3.status());
        assertEquals(Map.of("red/5/1", 1, "red/6/1", 2, "red/7/1", 3), p3.orderMap());
        assertEquals("red/7/1", p3.finalCard().orElseThrow().id());

        // 取消中间牌红 6 -> 剩余红 5、红 7 序号前移为 1、2，保留选择但判定非法组合并禁用出牌。
        assertTrue(selection.toggle(snap, card("red/6/1")));
        var broken = selection.evaluate(snap);
        assertFalse(broken.canSubmit());
        assertEquals(PlaySelection.Status.INVALID_COMBINATION, broken.status());
        assertEquals(Map.of("red/5/1", 1, "red/7/1", 2), broken.orderMap());

        // 切换决策窗口号（例如超时或换回合）自动清除失效选择。
        var nextWindow = normalSnapshot(2L, card("red/3/1"), hand,
                List.of(card("red/5/1"), card("red/6/1"), card("red/7/1")), true);
        assertFalse(selection.evaluate(nextWindow).canSubmit());
        assertFalse(selection.hasSelection());

        // 非组合模式（例如防御/摸后单出）点击另一张合法牌自动切换单选。
        var singleOnly = normalSnapshot(3L, card("red/3/1"), hand,
                List.of(card("red/5/1"), card("red/6/1")), false);
        assertTrue(selection.toggle(singleOnly, card("red/5/1")));
        assertEquals(List.of("red/5/1"), selection.selectedIds());
        assertTrue(selection.toggle(singleOnly, card("red/6/1")));
        assertEquals(List.of("red/6/1"), selection.selectedIds());
        assertTrue(selection.evaluate(singleOnly).canSubmit());
    }

    @Test
    public void cardTexturesMapAllStandardCardsAndRefreshOnCacheClear() {
        // 122 张标准牌全部映射到稳定合法路径，且同牌面副本共享 60 个唯一正面路径。
        var paths = StandardDeck.cards().stream().map(CardTextures::faceLocation).toList();
        assertEquals(122, paths.size());
        assertEquals(60, Set.copyOf(paths).size());
        assertEquals("pekora_game_plat:textures/gui/color_cards/cards/red/5.png",
                CardTextures.faceLocation(card("red/5/1")).toString());
        assertEquals(CardTextures.faceLocation(card("red/5/1")), CardTextures.faceLocation(card("red/5/2")));
        assertEquals("pekora_game_plat:textures/gui/color_cards/cards/none/wild_draw_four.png",
                CardTextures.faceLocation(card("none/wild_draw_four/1")).toString());
        assertEquals("pekora_game_plat:textures/gui/color_cards/card_back.png",
                CardTextures.backLocation().toString());

        // 资源包仅覆盖红 5 时，其余牌回退空；重载清空缓存后重新探测生效。
        var redFive = CardTextures.faceLocation(card("red/5/1"));
        var blueFive = CardTextures.faceLocation(card("blue/5/1"));
        var overrideEnabled = new AtomicBoolean(true);
        assertTrue(CardTextures.resolve(loc -> overrideEnabled.get() && loc.equals(redFive), redFive).isPresent());
        assertTrue(CardTextures.resolve(loc -> overrideEnabled.get() && loc.equals(redFive), blueFive).isEmpty());

        overrideEnabled.set(false);
        // 缓存未清前保持命中，模拟 F3 + T 清除缓存后立刻回退为程序绘制。
        assertTrue(CardTextures.resolve(loc -> overrideEnabled.get() && loc.equals(redFive), redFive).isPresent());
        CardTextures.clearCache();
        assertTrue(CardTextures.resolve(loc -> overrideEnabled.get() && loc.equals(redFive), redFive).isEmpty());
    }

    private static Card card(String id) {
        return StandardDeck.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }

    private static ColorCardsSnapshot normalSnapshot(long decisionNumber, Card top, List<Card> hand,
                                                     List<Card> playable, boolean combinationsAllowed) {
        var token = new Token(ROUND_ID, decisionNumber, 0);
        var decision = new Decision(token, Set.of(Action.PLAY, Action.DRAW), playable, combinationsAllowed, List.of());
        var table = new Table(top, new TableColors(top.color(), top.color()), 90, 0, true, 0, 0, false, 25_000L, false);
        return new ColorCardsSnapshot(DIM, BlockPos.ZERO, TABLE_ID, ROUND_ID,
                List.of(new SeatEntry(0, PLAYER, "Alice", hand.size())),
                Optional.of(table), Optional.of(new Personal(0, hand, Optional.of(decision))),
                Optional.empty(), 0L, Optional.empty());
    }
}
