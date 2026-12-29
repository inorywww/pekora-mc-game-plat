package dev.gameplat.scene.holdem;

import dev.gameplat.common.client.PlayerPortrait;
import dev.gameplat.common.client.ring.RingLayout;
import dev.gameplat.common.client.ring.RingTrack;
import dev.gameplat.common.client.ui.UiText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.UUID;

import static dev.gameplat.scene.holdem.Hud.*;

/** 仅原型使用的等距圆环。八席斜角与侧位中心纵向相差 44，标签和头像合计也不超过 44。 */
final class HudRing {
    private static final int MID = 87;
    private static final int RADIUS = 62;
    private static final int FACE = 14;

    private HudRing() {}

    static void draw(GuiGraphics g, DemoFrame f, int mouseX, int mouseY) {
        var slots = new ArrayList<RingLayout.Slot>();
        int start = f.seats().indexOf(f.self());
        int count = f.seats().size();
        for (int i = 0; i < count; i++) {
            double angle = i * 2 * Math.PI / count;
            slots.add(new RingLayout.Slot((start + i) % count,
                    MID - (int) Math.round(Math.sin(angle) * RADIUS),
                    MID + (int) Math.round(Math.cos(angle) * RADIUS), i == 0));
        }
        RingTrack.draw(g, new RingLayout(MID, RADIUS, FACE, slots, 1), f.ms() / 5500.0, true);
        frame(g, MID - 27, MID - 16, 54, 32);
        center(g, count + " 人桌", MID, MID - 10, GOLD);
        center(g, "我在 " + (f.viewer() + 1) + " 席", MID, MID + 1, MINT);
        for (var slot : slots) {
            var s = f.seats().get(slot.seat());
            int x = slot.x(), y = slot.y();
            boolean actor = s.chair() == f.actor();
            boolean winner = f.awards().containsKey(s.chair());
            int border = actor || slot.local() ? MINT : winner ? GOLD : TRIM;
            g.fill(x - 10, y - 10, x + 10, y + 10, INK);
            g.renderOutline(x - 9, y - 9, 18, 18, border);
            PlayerPortrait.draw(g, new UUID(11, s.chair()), x - 7, y - 7, FACE);
            if (s.folded()) g.fill(x - 9, y - 9, x + 9, y + 9, 0xA1071414);
            if (actor) {
                RingTrack.highlight(g, x, y, FACE);
                g.fill(x - 10, y + 8, x - 10 + Math.round(20 * remaining(f)), y + 10, GOLD);
            }
            String role = role(f, slot.seat());
            int color = s.folded() ? DIM : role.isEmpty() ? CREAM : GOLD;
            tag(g, x, y - 22, (s.chair() + 1) + (role.isEmpty() ? "" : " " + role), color,
                    actor ? JADE : INK);
            String amount = s.balance() == 0 && !s.folded() ? "全下 0" : Integer.toString(s.balance());
            tag(g, x, y + 10, amount, winner ? GOLD : s.folded() ? DIM : CREAM, winner ? JADE : INK);
            if (Math.abs(mouseX - x) <= 10 && Math.abs(mouseY - y) <= 10) detail(g, s, role);
        }
        if (f.viewer() == f.actor()) {
            g.fill(10, 353, 238, 356, INK);
            g.fill(10, 353, 10 + Math.round(228 * remaining(f)), 356, MINT);
        }
    }

    private static float remaining(DemoFrame f) {
        return 1 - Math.min(1, Math.max(0, f.ms() - f.actorSince()) / 20_000f);
    }

    private static String role(DemoFrame f, int index) {
        if (f.seats().size() == 2) return index == 0 ? "大盲" : "庄兼小盲";
        if (f.seats().get(index).chair() == f.dealer()) return "庄";
        if (index == 0) return "小盲";
        return index == 1 ? "大盲" : "";
    }

    private static void tag(GuiGraphics g, int x, int y, String label, int color, int bg) {
        int half = (Minecraft.getInstance().font.width(label) + 7) / 2;
        g.fill(x - half, y, x + half, y + 12, bg);
        center(g, label, x, y + 2, color);
    }

    private static void detail(GuiGraphics g, DemoFrame.Seat s, String role) {
        // 弹层固定在圆环下，避免斜角头像的长用户名伸入公共牌区。
        frame(g, 6, 175, 162, 47);
        String name = UiText.fit(Minecraft.getInstance().font, s.name(), 146);
        center(g, name, MID, 182, GOLD);
        center(g, (s.chair() + 1) + " 号席  " + role + "   余额 " + s.balance(), MID, 194, CREAM);
        center(g, "本轮 " + s.paid() + "    本手 " + s.invested(), MID, 206, MINT);
    }
}
