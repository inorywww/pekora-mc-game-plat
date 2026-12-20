package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandArrival;
import dev.gameplat.common.client.colorcards.hand.HandDeparture;
import dev.gameplat.common.client.colorcards.hand.HandReorder;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;

import static dev.gameplat.common.client.colorcards.screen.ScreenStyle.*;

final class HandPanel {
    private final HandReorder handReorder = new HandReorder();
    private final HandDeparture handDeparture = new HandDeparture();
    private final CardInspection inspection = new CardInspection();
    private int scrollOffset;

    record Sample(HandArrival.Frame frame, HandReorder.Context context, String hoveredCardId, long now) {}

    // 两条路径都采样动画中的实际位置，点击不使用排序后的最终坐标。
    Sample sample(ColorCardsSnapshot snapshot, HandSelection.Preview preview, int width, int height,
                  double mouseX, double mouseY, boolean blocked) {
        var table = snapshot.table().orElseThrow();
        var personal = snapshot.personal().orElseThrow();
        long now = Util.getMillis();
        var handContext = handContext(snapshot, personal, width, height);
        var handTarget = CardHandLayout.compute(width, height, personal.hand(),
                preview.orderMap(), preview.interactiveIds(), scrollOffset);
        scrollOffset = handTarget.scrollOffset();
        String hoveredCardId = blocked
                ? null : handReorder.hoverHitTest(handContext, handTarget, mouseX, mouseY, now).orElse(null);
        var handFrame = displayedHandFrame(snapshot, table, personal, handTarget, handContext, hoveredCardId, now);
        return new Sample(handFrame, handContext, hoveredCardId, now);
    }

    void draw(GuiGraphics g, Font font, int width, int height, Sample sample, boolean inspecting) {
        var handFrame = sample.frame();
        var handLayout = handFrame.layout();
        var hoveredCardId = sample.hoveredCardId();
        var departingGhosts = handDeparture.sample(sample.context(), handFrame, sample.now());

        // 手牌条背景与逐张绘制（裁剪在视口范围内，与 hitTest 边界完全一致；悬停上浮已由 HandReorder 连续插值）。
        int stripTop = handLayout.baseY() - CardHandLayout.SELECTED_LIFT - 4;
        g.fill(handLayout.viewportLeft() - 2, stripTop, handLayout.viewportRight() + 2, height - 4, 0x6412100C);
        g.enableScissor(handLayout.viewportLeft(), 0, handLayout.viewportRight(), height);
        var slots = handLayout.slots();
        var visuals = handFrame.visuals();
        for (int i = 0; i < slots.size(); i++) {
            var slot = slots.get(i);
            var visual = visuals.get(i);
            if (visual.alpha() <= 0.01f) continue;
            boolean hovered = slot.card().id().equals(hoveredCardId);
            CardFaceRenderer.drawCard(g, font, slot.card(), slot.x(), slot.y(), slot.width(), slot.height(),
                    inspecting || slot.interactive(), slot.selected(), slot.orderNumber(), hovered,
                    visual.alpha(), visual.highlight());
        }
        for (var ghost : departingGhosts) {
            CardFaceRenderer.drawCard(g, font, ghost.card(), ghost.x(), ghost.y(),
                    ghost.width(), ghost.height(), true, false, 0, false, ghost.alpha(), 0.0f);
        }
        g.disableScissor();
        if (inspecting) inspection.draw(g, font, sample);
        else inspection.reset();

        if (handLayout.canScroll()) {
            int y = handLayout.baseY() + CardHandLayout.CARD_HEIGHT / 2 - 4;
            if (handLayout.scrollOffset() > 0) g.drawCenteredString(font, "<", 6, y, TEXT_GOLD);
            if (handLayout.scrollOffset() < handLayout.maxScroll()) g.drawCenteredString(font, ">", width - 6, y, TEXT_GOLD);
        }
    }

    boolean page(CardHandLayout layout, double x, double y) {
        int next = layout.pageAt(x, y);
        if (next == scrollOffset) return false;
        int dx = scrollOffset - next;
        scrollOffset = next;
        handReorder.shiftHorizontal(dx);
        handDeparture.shiftHorizontal(dx);
        inspection.reset();
        return true;
    }

    void reset() {
        inspection.reset();
        scrollOffset = 0;
        handReorder.reset();
        handDeparture.reset();
    }

    private HandReorder.Context handContext(ColorCardsSnapshot snapshot, Personal personal, int width, int height) {
        return new HandReorder.Context(snapshot.tableId(), snapshot.roundId(), personal.seat(), width, height);
    }

    private HandArrival.Frame displayedHandFrame(ColorCardsSnapshot snapshot, Table table, Personal personal,
                                                 CardHandLayout target, HandReorder.Context context,
                                                 @javax.annotation.Nullable String hoveredCardId, long now) {
        var reordered = handReorder.sample(context, target, hoveredCardId, now);
        // 正常操作不等动画：已有本人决策或牌局暂停时直接全不透明展示，不受发牌淡入遮挡。
        Optional<float[]> dealAlphas = (personal.decision().isPresent() || table.paused())
                ? Optional.empty()
                : ClientTabletops.openingDealAlphas(snapshot.dimension(), snapshot.center(),
                snapshot.tableId(), snapshot.roundId(), personal.seat());
        return ClientColorCards.handArrival().apply(reordered, dealAlphas, now);
    }
}
