package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.card.HandTray;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandArrival;
import dev.gameplat.common.client.colorcards.hand.HandDeparture;
import dev.gameplat.common.client.colorcards.hand.HandReorder;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.hand.HandTransform;
import dev.gameplat.common.client.colorcards.hand.DefensePreview;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;

final class HandPanel {
    private final HandReorder handReorder = new HandReorder();
    private final HandDeparture handDeparture = new HandDeparture();
    private final ActionFeedback feedback = new ActionFeedback();
    private final CardInspection inspection = new CardInspection();
    private final HandTransform.Motion zoom = new HandTransform.Motion();
    private Presented presented;
    private int page;
    private String hovered;
    private HandReorder.Context pageContext;

    record Sample(ColorCardsSnapshot snapshot, HandArrival.Frame frame, HandReorder.Context context, String hoveredCardId, long now,
                  HandTransform transform, boolean choosing, HandSelection.Preview preview, Optional<DefensePreview> defense) {
        boolean multiple() { return preview.selected().size() > 1; }
    }

    // 只用上一次真正绘制的牌位命中，低帧率下点击也不会被下一帧缩放或重排带偏。
    record Presented(HandArrival.Frame frame, HandTransform transform) {}

    Presented presented() { return presented; }

    Sample sample(ColorCardsSnapshot snapshot, HandSelection.Preview preview, int width, int height,
                  double mouseX, double mouseY, boolean blocked, boolean compact) {
        var table = snapshot.table().orElseThrow();
        var personal = snapshot.personal().orElseThrow();
        long now = Util.getMillis();
        var handContext = handContext(snapshot, personal, width, height);
        if (!handContext.equals(pageContext)) {
            reset();
            pageContext = handContext;
        }
        var handTarget = CardHandLayout.compute(width, height, ClientColorCards.visibleHand(snapshot, now),
                preview.orderMap(), preview.interactiveIds(), page, preview.outcome().automatic());
        if (page != handTarget.pages().page()) {
            inspection.reset();
            hovered = null;
        }
        page = handTarget.pages().page();
        // 选色期间仍保留手牌，避免悬停说明遮住圆盘。
        blocked |= ColorWheel.decision(snapshot).isPresent();
        // 先计算重排和收牌抬升后的实际牌面，悬停目标再驱动下一帧的上浮。
        var handFrame = displayedHandFrame(snapshot, table, personal, handTarget, handContext,
                blocked ? null : hovered, now);
        var mc = Minecraft.getInstance();
        boolean extraRow = compact && mc.gameMode != null && mc.gameMode.canHurtPlayer() && mc.player != null
                && (mc.player.getArmorValue() > 0 || mc.player.getMaxHealth() + mc.player.getAbsorptionAmount() > 20
                || mc.player.getAirSupply() < mc.player.getMaxAirSupply());
        var transform = zoom.sample(width, height, compact, extraRow, now);
        hovered = blocked ? null : handFrame.hoverTarget(transform.localX(mouseX), transform.localY(mouseY), hovered).orElse(null);
        feedback.sync(snapshot);
        return new Sample(snapshot, handFrame, handContext, hovered, now, transform,
                personal.decision().filter(d -> !d.automatic()).isPresent(), preview, DefensePreview.from(snapshot, preview));
    }

    void draw(GuiGraphics g, Font font, Sample sample) {
        var transform = sample.transform();
        presented = new Presented(sample.frame(), transform);
        g.pose().pushPose();
        try {
            g.pose().translate(transform.offsetX(), transform.offsetY(), 0);
            g.pose().scale(transform.scale(), transform.scale(), 1);
            drawCards(g, font, sample);
        } finally {
            g.pose().popPose();
        }
    }

    private void drawCards(GuiGraphics g, Font font, Sample sample) {
        var handFrame = sample.frame();
        var handLayout = handFrame.layout();
        var hoveredCardId = sample.hoveredCardId();
        var departingGhosts = handDeparture.sample(sample.context(), handFrame, sample.now());

        // 放大牌最后绘制，不能由右侧邻牌或离手残影遮挡。
        HandTray.draw(g, handLayout);
        int top = -1;
        var slots = handLayout.slots();
        var visuals = handFrame.visuals();
        for (int i = 0; i < slots.size(); i++) {
            var slot = slots.get(i);
            var visual = visuals.get(i);
            if (visual.alpha() <= 0.01f) continue;
            if (slot.card().id().equals(hoveredCardId)) {
                top = i;
                continue;
            }
            var face = HandFace.of(slot, sample.choosing(), sample.multiple(), false);
            face.draw(g, font, slot, visual, false, HandFace.covered(slots, i), sample.preview());
            flash(g, face, slot.card().id(), sample.now());
        }
        for (var ghost : departingGhosts) {
            CardFaceRenderer.drawCard(g, font, ghost.card(), ghost.x(), ghost.y(),
                    ghost.width(), ghost.height(), true, false, 0, false, ghost.alpha(), 0.0f, false);
        }
        HandPageControls.draw(g, handLayout);
        if (top >= 0) {
            var slot = slots.get(top);
            var face = HandFace.of(slot, sample.choosing(), sample.multiple(), true);
            // 字体阴影也会写深度，单靠绘制顺序不能完全盖住邻牌文字。
            g.pose().pushPose();
            try {
                g.pose().translate(0, 0, 10);
                face.draw(g, font, slot, visuals.get(top), true, false, sample.preview());
                boolean overLimit = sample.defense().filter(d -> d.before().active())
                        .filter(d -> d.exceedsLimit(slot.card().kind())).isPresent();
                flash(g, face, slot.card().id(), sample.now());
                String reason = null;
                if (sample.choosing() && !slot.interactive() && !slot.selected()) {
                    reason = overLimit ? "over_limit" : ActionFeedback.reason(sample.snapshot(), slot.card().kind(),
                            !sample.preview().selected().isEmpty(), sample.preview().outcome().automatic().contains(slot.card().id()));
                }
                inspection.draw(g, font, slot, face, handLayout.baseY(), sample.now(), reason);
            } finally {
                g.pose().popPose();
            }
        } else {
            inspection.reset();
        }
    }

    private void flash(GuiGraphics g, HandFace face, String id, long now) {
        if (!feedback.flashing(id, now)) return;
        for (int i = 0; i < 2; i++) {
            g.renderOutline(face.x() + i, face.y() + i, face.width() - 2 * i, face.height() - 2 * i, 0xFFFF3838);
        }
    }

    void invalid(String id) {
        inspection.reset();
        feedback.invalid(id, Util.getMillis());
    }

    void drawNotice(GuiGraphics g, Font font, Sample sample) {
        boolean expired = ClientColorCards.progress(sample.now())
                .filter(p -> p.forViewer(sample.snapshot()).remainingMillis() == 0).isPresent();
        if (ClientColorCards.waiting(sample.now())) {
            ActionFeedback.waiting(g, ActionFeedback.statusY(sample), sample.now());
        } else if (ClientColorCards.rejected(sample.snapshot(), sample.now())) {
            ActionFeedback.notice(g, font, ActionFeedback.statusY(sample), "rejected");
        } else if (feedback.timeout(expired && !ClientColorCards.alreadySubmitted(sample.snapshot()), sample.now())) {
            ActionFeedback.notice(g, font, ActionFeedback.statusY(sample), "time_up");
        }
    }

    void dismissDescription() {
        inspection.dismiss();
    }

    boolean page(CardHandLayout layout, double x, double y) {
        int next = layout.pageAt(x, y);
        if (next == page) return false;
        hovered = null;
        page = next;
        presented = null;
        handReorder.reset();
        handDeparture.reset();
        inspection.reset();
        return true;
    }

    void reset() {
        inspection.reset();
        hovered = null;
        page = 0;
        pageContext = null;
        presented = null;
        zoom.reset();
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
