package dev.gameplat.common.client.colorcards.screen;

import com.mojang.math.Axis;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.effect.EffectFrame;
import dev.gameplat.common.client.colorcards.audio.CardAudio;
import dev.gameplat.common.client.colorcards.audio.CardCue;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.card.HandTray;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandArrival;
import dev.gameplat.common.client.colorcards.hand.HandDeparture;
import dev.gameplat.common.client.colorcards.hand.HandReorder;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.hand.HandTransform;
import dev.gameplat.common.client.colorcards.hand.LocalThrow;
import dev.gameplat.common.client.colorcards.hand.DefensePreview;
import dev.gameplat.common.client.colorcards.input.CardInputMode;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Personal;
import dev.gameplat.engine.games.colorcards.view.ColorCardsView.Table;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;

final class HandPanel {
    private final HandMotion motion = new HandMotion();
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
                  HandTransform transform, boolean choosing, int waitShade,
                  HandSelection.Preview preview, Optional<DefensePreview> defense) {
        int actionBaseY() {
            return HandPanel.actionBaseY(frame.layout(), transform, CardInputMode.automatic(snapshot));
        }
        boolean multiple() { return preview.selected().size() > 1; }
    }

    // 只用上一次真正绘制的牌位命中，低帧率下点击也不会被下一帧缩放或重排带偏。
    record Presented(HandArrival.Frame frame, HandTransform transform) {
        int actionBaseY(boolean automatic) {
            return HandPanel.actionBaseY(frame.layout(), transform, automatic);
        }
    }

    // 自动操作取实际首排，防止末页只有一排时留下整排空隙。普通操作翻页时位置稳定。
    static int actionBaseY(CardHandLayout layout, HandTransform transform, boolean automatic) {
        int base = automatic ? HandTray.firstRow(layout) : layout.baseY();
        return Math.round(base * transform.scale() + transform.offsetY());
    }

    static int automaticTop(CardHandLayout layout, HandTransform transform) {
        // 给托板边框和牌面悬停抬升各留 6 个单位。
        return actionBaseY(layout, transform, true) - 12;
    }

    Presented presented() { return presented; }

    Sample sample(ColorCardsSnapshot snapshot, HandSelection.Preview preview, int width, int height,
                  double mouseX, double mouseY, boolean blocked, boolean compact, int handBottom) {
        var table = snapshot.table().orElseThrow();
        var personal = snapshot.personal().orElseThrow();
        long now = EffectFrame.time(Util.getMillis());
        var handContext = handContext(snapshot, personal, width, height);
        if (!handContext.equals(pageContext)) {
            reset();
            pageContext = handContext;
        }
        var handTarget = CardHandLayout.compute(width, height, ClientColorCards.visibleHand(snapshot, now),
                preview.orderMap(), preview.interactiveIds(), page, preview.outcome().automatic());
        if (page != handTarget.pages().page()) {
            inspection.reset();
            motion.reset();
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
        var transform = zoom.sample(width, height, compact, extraRow, handBottom, now);
        double pointer = transform.localX(mouseX);
        var next = blocked ? null : handFrame.hoverTarget(pointer, transform.localY(mouseY), hovered).orElse(null);
        if (next != null && !next.equals(hovered) && !ClientColorCards.alreadySubmitted(snapshot)) {
            CardAudio.gesture(CardCue.HOVER);
        }
        hovered = next;
        motion.update(handFrame.layout().slots(), hovered, pointer, now);
        feedback.sync(snapshot);
        return new Sample(snapshot, handFrame, handContext, hovered, now, transform,
                personal.decision().filter(d -> !d.automatic()).isPresent(), HandFace.waitShade(snapshot),
                preview, DefensePreview.from(snapshot, preview));
    }

    void draw(GuiGraphics g, Font font, Sample sample) {
        var transform = sample.transform();
        presented = new Presented(sample.frame(), transform);
        var flight = LocalThrow.sample(sample.snapshot().center(), sample.now());
        g.pose().pushPose();
        try {
            g.pose().translate(transform.offsetX(), transform.offsetY(), 0);
            g.pose().scale(transform.scale(), transform.scale(), 1);
            drawCards(g, font, sample, flight);
        } finally {
            g.pose().popPose();
        }
        ThrowOverlay.draw(g, font, flight);
    }

    private void drawCards(GuiGraphics g, Font font, Sample sample, LocalThrow flight) {
        var handFrame = sample.frame();
        var handLayout = handFrame.layout();
        var hoveredCardId = sample.hoveredCardId();
        // 回执先到时仍在近景持牌。只有等不到公共批次时才沿用短淡出。
        var departingGhosts = flight == null
                ? handDeparture.sample(sample.context(), handFrame, sample.now(), ClientColorCards.playLaunch())
                : java.util.List.<HandDeparture.Ghost>of();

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
            drawFace(g, font, sample, i, false);
        }
        for (var ghost : departingGhosts) {
            CardFaceRenderer.drawCard(g, font, ghost.card(), ghost.x(), ghost.y(),
                    ghost.width(), ghost.height(), true, false, 0, false, ghost.alpha(), 0.0f, false);
        }
        HandPageControls.draw(g, handLayout);
        if (top >= 0) {
            var slot = slots.get(top);
            // 字体阴影也会写深度，单靠绘制顺序不能完全盖住邻牌文字。
            g.pose().pushPose();
            try {
                g.pose().translate(0, 0, 10);
                var face = drawFace(g, font, sample, top, true);
                boolean overLimit = sample.defense().filter(d -> d.before().active())
                        .filter(d -> d.exceedsLimit(slot.card().kind())).isPresent();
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

    private HandFace drawFace(GuiGraphics g, Font font, Sample sample, int index, boolean over) {
        var slots = sample.frame().layout().slots();
        var slot = slots.get(index);
        String id = slot.card().id();
        var launch = ClientColorCards.playLaunch();
        var pose = motion.pose(slots, index, launch.charging(id), sample.now());
        var face = HandFace.of(slot, sample.choosing(), sample.multiple(), pose.emphasis());
        float dx = pose.offsetX() + feedback.shake(id, sample.now());
        var fold = HandCorner.sample(sample, id);
        float dy = pose.offsetY() - 6 * fold.lift();
        float cx = face.x() + face.width() / 2f, cy = face.y() + face.height() / 2f;
        g.pose().pushPose();
        try {
            g.pose().translate(dx, dy, 0);
            float tilt = pose.tilt() * (1 - fold.lift());
            if (tilt != 0) {
                g.pose().translate(cx, cy, 0);
                g.pose().mulPose(Axis.ZP.rotationDegrees(tilt));
                g.pose().translate(-cx, -cy, 0);
            }
            face.draw(g, font, slot, sample.frame().visuals().get(index), over,
                    !over && HandFace.covered(slots, index), sample.preview(), sample.waitShade());
            HandCorner.draw(g, face, fold);
            flash(g, face, id, sample.now());
            launch.present(sample.context(), sample.transform(), id, face.x() + dx, face.y() + dy,
                    face.width(), face.height());
            return face;
        } finally {
            g.pose().popPose();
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
        CardAudio.gesture(CardCue.INVALID);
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
        motion.reset();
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
        motion.reset();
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
        // 需要用牌的操作或牌局暂停时，直接显示全部手牌。
        Optional<float[]> dealAlphas = (HandArrival.needsHandNow(personal) || table.paused())
                ? Optional.empty()
                : ClientTabletops.openingDealAlphas(snapshot.dimension(), snapshot.center(),
                snapshot.tableId(), snapshot.roundId(), personal.seat(), now);
        return ClientColorCards.handArrival().apply(reordered, dealAlphas, now);
    }
}
