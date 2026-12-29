package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.texasholdem.showdown.ShowdownCards;
import dev.gameplat.common.client.texasholdem.showdown.ShowdownMotion;
import dev.gameplat.common.client.ui.TableHud;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import net.minecraft.Util;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

import static dev.gameplat.common.client.texasholdem.HoldemHud.*;
import static dev.gameplat.common.client.texasholdem.HoldemSettlementText.*;
import static dev.gameplat.common.client.texasholdem.HoldemStyle.*;
import static dev.gameplat.common.client.texasholdem.showdown.ShowdownMotion.ease;

/** 同框显示已摊开的牌。补牌期间只绘制当前已知的牌，不计算或提前揭示赢家。 */
final class HoldemShowdown {
    final GuiGraphics g;
    private final Font font;
    final HoldemState state;
    final HoldemFrame frame;
    final HoldemSettlementText info;
    final ShowdownMotion motion;
    private final boolean runout;
    private final Start start;

    // 把上一帧 HUD 的公牌框换算到结算设计坐标，不因快捷栏重现而瞬移。
    private record Start(float x, float width, float top, float height, float card, int age) {
        static Start from(HoldemState state, HoldemLayout layout) {
            var exit = HoldemClient.exit(state);
            if (exit == null || exit.next() || exit.last() == null) return null;
            var old = exit.last();
            var pose = HoldemSettlement.place(layout);
            int span = old.boardWidth();
            int size = old.boardCard();
            int height = HoldemLayout.boardHeight(exit.frame().visibleCards(), size);
            return new Start(110 + (old.boardLeft() - pose.x()) / pose.scale(), span / pose.scale(),
                    16 + (TableHud.TOP - pose.y()) / pose.scale(), height / pose.scale(), size / pose.scale(),
                    exit.age(Util.getMillis()));
        }
        float mix(float from, float to) { return from + (to - from) * ease(age, 425); }
    }
    private final List<ShowdownCards.Side> sides;

    HoldemShowdown(GuiGraphics g, Font font, HoldemState state, HoldemFrame frame, HoldemLayout layout) {
        this.g = g;
        this.font = font;
        this.state = state;
        this.frame = frame;
        start = Start.from(state, layout);
        info = state.view().result().isPresent() ? HoldemClient.settlement(state) : null;
        runout = info == null || frame.motion().runout() || frame.motion().fromBoard() < frame.boardSize();
        sides = info == null ? ShowdownCards.sides(state.view(), state.self()) : info.cards.sides();
        motion = info == null ? new ShowdownMotion.At(0, -1, false) : frame.timeline(state);
    }

    static void runout(GuiGraphics g, Font font, HoldemState s, HoldemFrame frame, HoldemLayout layout) {
        var place = HoldemSettlement.place(layout);
        g.pose().pushPose();
        g.pose().translate(place.x(), place.y(), 0);
        g.pose().scale(place.scale(), place.scale(), 1);
        g.pose().translate(-110, -16, 0);
        new HoldemShowdown(g, font, s, frame, layout).draw();
        g.pose().popPose();
    }

    void draw() {
        // 全下补牌前的退款和最后一次下注结束后的退款只播其中一次。
        boolean refund = frame.refundAmount() > 0 && frame.elapsed() >= frame.motion().refundStart()
                && frame.elapsed() < frame.motion().refundEnd();
        int pool = frame.activePool(state);
        if (refund || info != null && (motion.fold() || pool >= 0)) {
            new HoldemAwards(this).draw(refund, pool);
            return;
        }
        float spread = runout || info != null && info.result.refundMillis() > 0 ? 1 : motion.widen();
        int x = Math.round(218 - 108 * spread);
        int top = Math.round(8 + 8 * spread);
        background(x, top, Math.round(78 + 48 * spread));
        reveal();
        board(spread);
    }

    float entering() { return start == null ? 1 : ease(start.age - 290, 155); }

    void background(int x, int top, int h) {
        if (start == null) panel(g, x, top, 640 - 2 * x, h);
        else panel(g, Math.round(start.mix(start.x, x)), Math.round(start.mix(start.top, top)),
                Math.round(start.mix(start.width, 640 - 2 * x)), Math.round(start.mix(start.height, h)));
    }

    private void reveal() {
        int ms = motion.afterBet();
        float entering = start == null ? 1 : ease(start.age - 135, 285);
        float intro = runout ? entering : ease(ms - 185, 390);
        float clear = motion.clear();
        int pot = info == null ? state.view().pot() : info.result.pools().get(0).pot().amount();
        if (!runout) layer(g, entering * (1 - ease(ms, 150)), -3 * motion.widen(), () ->
                label(t("board_pot", num(pot)), 320, 20, 190, 1.1f, GOLD));
        layer(g, intro * clear, -4 * (1 - intro), () -> {
            int length = Math.round(59 * (runout ? 1 : ease(ms - 475, 255)));
            if (length > 0) {
                g.fill(188 - length, 34, 188, 35, LINE);
                g.fill(452, 34, 452 + length, 35, LINE);
                diamond(188);
                diamond(452);
            }
            if (state.paused()) label(text("paused"), 320, 34, 252, 1.55f, GOLD);
            else if (info == null || frame.visibleCards() < 5) label(t("runout"), 320, 34, 252, 1.55f, CREAM);
            else label(t(runout ? "dealt" : sides.size() == 2 ? "reveal" : "reveal_many"),
                    320, 34, 252, 1.55f, GOLD);
        });
        layer(g, (runout ? entering() : ease(ms - 575, 295)) * clear, 0, () -> {
            label(t("board"), 320, 59, 172, 1.1f, DIM);
            label(info != null && info.multiple() ? text("main_pool", pot) : t("pot", num(pot)),
                    320, 121, 172, 1.1f, GOLD);
        });
        float alpha = runout ? clear * entering() : motion.sides();
        if (alpha > 0) for (var side : sides) side(side, alpha);
    }

    private void diamond(int x) {
        for (int j = -2; j <= 2; j++) {
            int span = 2 - Math.abs(j);
            g.fill(x - span, 34 + j, x + span + 1, 35 + j, GOLD);
        }
    }

    private void side(ShowdownCards.Side side, float alpha) {
        int seat = side.seat(), x = side.x(), y = side.y();
        boolean me = seat == state.self(), compact = side.compact();
        int nameX = compact ? x + side.width() + 2 : x;
        int span = compact ? 88 - 2 * side.width() : 88;
        int half = compact ? side.width() * 3 / 4 + 1 : 39;
        g.pose().pushPose();
        if (motion.opening() < 0) g.pose().translate((x < 320 ? 13 : -13) * (1 - alpha), 0, 0);
        layer(g, alpha, 0, () -> {
            g.fill(x - 47, y - half, x + 47, y + half, me ? JADE : 0xFF0C322C);
            if (me) g.fill(x - 47, y - half, x - 45, y + half, MINT);
            var name = me ? t("you") : Component.literal(HoldemRing.scoreName(state, seat));
            label(name, nameX, compact ? y - 5 : 59, span, 1.12f, me ? MINT : CREAM);
            for (int i = 0; i < 2; i++) {
                var id = state.view().showdown().get(seat).get(i);
                card(id, side.cardX(i), y, side.width(), frame.showdownFlip(state, seat, i), false, 0);
            }
        });
        g.pose().popPose();
    }

    private void board(float spread) {
        float w = 34 - 4 * spread;
        layer(g, motion.clear(), 0, () -> {
            for (int i = 0; i < frame.boardSize(); i++) {
                var id = state.view().board().get(i);
                float turn = frame.flip(i);
                if (turn < 0) continue;
                float dx = runout ? (float) (frame.boardX(i) * 100) : (i - 2) * (w + 2);
                float x = 320 + dx, y = 53 + 37 * spread, size = w;
                if (start != null && i < frame.motion().fromBoard()) {
                    float offset = i - (frame.motion().fromBoard() - 1) * .5f;
                    x = start.mix(start.x + start.width / 2 + offset * (start.card + 2), x);
                    y = start.mix(start.top + HoldemLayout.CARDS_TOP + .75f * start.card, y);
                    size = start.mix(start.card, size);
                }
                card(id, x, y, size, turn, false, 0);
            }
        });
    }

    void card(HoldemCard card, float x, float y, float w, float turn, boolean goldBorder, float shade) {
        float width = Math.abs((float) Math.cos(Math.PI * turn));
        if (width < .02f) return;
        g.pose().pushPose();
        g.pose().translate(x, y - 2 * Math.sin(Math.PI * turn), 0);
        g.pose().scale(w / 32 * width, w / 32, 1);
        face(g, turn < .5f ? "back" : card.id(), -16, -24, 32);
        if (shade > 0) {
            g.fill(-16, -24, 16, 24, (Math.round(160 * shade) << 24) | 0x082B25);
        } else if (goldBorder) {
            g.renderOutline(-17, -25, 34, 50, GOLD);
            g.renderOutline(-16, -24, 32, 48, GOLD);
        }
        g.pose().popPose();
    }

    void label(Component s, int x, int y, int span, float scale, int color) {
        scale = Math.min(scale, (float) span / Math.max(1, font.width(s)));
        g.pose().pushPose();
        g.pose().translate(x, y - 4 * scale, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, s, 0, 0, color);
        g.pose().popPose();
    }
}
