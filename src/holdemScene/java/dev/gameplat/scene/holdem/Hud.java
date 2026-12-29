package dev.gameplat.scene.holdem;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** T1 固定 GUI 3 的演示界面。动作和金额仅供查看，不向世界或牌局提交输入。 */
final class Hud {
    static final int CREAM = 0xFFFFF4D9;
    static final int GOLD = 0xFFFFD277;
    static final int MINT = 0xFF8DFFCD;
    static final int DIM = 0xFFB5C7BB;
    static final int INK = 0xFF122520;
    static final int JADE = 0xFF1C5849;
    static final int TRIM = 0xFFC5995D;
    private static final int WOOD = 0xFF543223;

    private Hud() {}

    static void draw(GuiGraphics g, DemoFrame f, int mouseX, int mouseY) {
        board(g, f);
        if (f.showdown()) revealed(g, f);
        hand(g, f);
        status(g, f);
        if (!f.awards().isEmpty()) awards(g, f);
        else if (f.panel() == DemoFrame.Panel.CONFIRM) confirm(g);
        else if (f.panel() == DemoFrame.Panel.AMOUNT) amount(g);
        HudRing.draw(g, f, mouseX, mouseY);
    }

    private static void board(GuiGraphics g, DemoFrame f) {
        frame(g, 225, 5, 190, 76);
        int count = f.seats().size();
        center(g, "第 " + (count == 2 ? 1 : 2) + " / " + (2 * count) + " 手", 260, 13, CREAM);
        center(g, f.street(), 320, 13, MINT);
        center(g, "底池 " + f.pot(), 380, 13, GOLD);
        for (int i = 0; i < 5; i++) {
            int x = 233 + i * 36;
            if (i < f.board().size()) card(g, f.board().get(i), x, 26, 30);
            else {
                g.fill(x, 26, x + 30, 71, INK);
                g.renderOutline(x, 26, 30, 45, 0xFF346453);
            }
        }
    }

    // 端位看对面时牌面接近水平。只在摊牌之后复示仍在争池的两张牌。
    private static void revealed(GuiGraphics g, DemoFrame f) {
        var shown = f.seats().stream().filter(f::revealed).toList();
        int x = 320 - shown.size() * 28;
        for (var seat : shown) {
            frame(g, x, 84, 56, 33);
            boolean winner = f.awards().containsKey(seat.chair());
            center(g, Integer.toString(seat.chair() + 1), x + 10, 96, winner ? GOLD : CREAM);
            card(g, seat.cards().get(0), x + 17, 88, 16);
            card(g, seat.cards().get(1), x + 35, 88, 16);
            if (winner) g.renderOutline(x, 84, 56, 33, GOLD);
            x += 56;
        }
    }

    private static void hand(GuiGraphics g, DemoFrame f) {
        var self = f.self();
        boolean active = f.actor() == f.viewer() || f.panel() != DemoFrame.Panel.NONE;
        int w = active ? 48 : 36;
        int y = 349 - w * 3 / 2;
        int index = f.seats().indexOf(self);
        for (int i = 0; i < self.cards().size(); i++) {
            if (f.deal(index, i) < 1) continue;
            int x = i == 0 ? 317 - w : 323;
            card(g, self.cards().get(i), x, y, w);
            if (self.folded()) g.fill(x, y, x + w, 349, 0x930A1917);
        }
    }

    static void card(GuiGraphics g, String id, int x, int y, int w) {
        var texture = ResourceLocation.tryBuild(GamePlat.MOD_ID, "textures/gui/doudizhu/cards/" + id + ".png");
        int h = w * 3 / 2;
        g.fill(x + 1, y + 2, x + w + 1, y + h + 2, 0x8D0C1511);
        // fill 画完阴影会关闭混合。淡入淡出期间必须在贴牌之前重新开启。
        if (SettlementPreview.ENABLED) RenderSystem.enableBlend();
        g.blit(texture, x, y, 0, 0, w, h, w, h);
        if (SettlementPreview.ENABLED) RenderSystem.disableBlend();
    }

    private static void status(GuiGraphics g, DemoFrame f) {
        var s = f.self();
        frame(g, 10, 303, 228, 48);
        center(g, "我 · " + (s.chair() + 1) + " 号席", 48, 312, MINT);
        center(g, "余额 " + s.balance(), 123, 312, GOLD);
        center(g, "本轮 " + s.paid(), 196, 312, CREAM);
        g.fill(19, 325, 229, 326, 0xFF477366);
        center(g, UiText.fit(Minecraft.getInstance().font, f.action(), 206), 124, 332, CREAM);
    }

    private static void awards(GuiGraphics g, DemoFrame f) {
        frame(g, 402, 290, 228, 61);
        String pot = f.poolNumber() == 1 ? "主池" : "边池 " + (f.poolNumber() - 1);
        int total = f.awards().values().stream().mapToInt(Integer::intValue).sum();
        center(g, pot + "  ·  " + total, 466, 300, GOLD);
        center(g, "分池 " + f.poolNumber() + " / " + f.poolCount(), 578, 300, DIM);
        g.fill(411, 313, 621, 314, 0xFF477366);
        int width = 210 / f.awards().size();
        int x = 411 + width / 2;
        // 与分余数相同，按庄左起顺时针读获奖席，不依赖 Map 的迭代顺序。
        for (var seat : f.seats()) {
            if (!f.awards().containsKey(seat.chair())) continue;
            String label = (seat.chair() + 1) + " 号  " + seat.name();
            center(g, UiText.fit(Minecraft.getInstance().font, label, width - 6), x, 319, CREAM);
            center(g, "+" + f.awards().get(seat.chair()), x, 332, MINT);
            x += width;
        }
    }

    private static void amount(GuiGraphics g) {
        frame(g, 402, 262, 228, 89);
        center(g, "目标 60", 441, 271, GOLD);
        center(g, "再付 50", 515, 271, CREAM);
        center(g, "付后 940", 589, 271, MINT);
        // 单挑未加注，半池与最小额重合，示意时只保留最小额。
        button(g, 411, 285, 64, "最小 40", JADE);
        button(g, 479, 285, 64, "满池 60", 0xFF946326);
        button(g, 547, 285, 74, "全下 1000", 0xFF8D4035);
        center(g, "-1", 424, 308, CREAM);
        g.fill(439, 311, 554, 314, INK);
        g.fill(441, 309, 446, 316, GOLD);
        center(g, "+1", 571, 308, CREAM);
        g.fill(588, 306, 621, 319, INK);
        center(g, "60", 604, 308, CREAM);
        button(g, 411, 323, 64, "返回", WOOD);
        button(g, 479, 323, 142, "确认加注到 60", 0xFF23785F);
    }

    private static void confirm(GuiGraphics g) {
        frame(g, 402, 264, 228, 87);
        center(g, "全下到 1000", 516, 273, GOLD);
        center(g, "本轮已投 10    再付 990    剩余 0", 516, 289, CREAM);
        button(g, 411, 309, 98, "取消", JADE);
        button(g, 513, 309, 108, "确认全下", 0xFFA44230);
        center(g, "演示中，不会实际扣款", 516, 334, DIM);
    }

    private static void button(GuiGraphics g, int x, int y, int w, String text, int color) {
        g.fill(x, y, x + w, y + 19, INK);
        g.fill(x + 1, y + 1, x + w - 1, y + 17, color);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x44FFFFFF);
        center(g, text, x + w / 2, y + 5, CREAM);
    }

    static void center(GuiGraphics g, String text, int x, int y, int color) {
        g.drawCenteredString(Minecraft.getInstance().font, text, x, y, color);
    }

    static void frame(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x6608110D);
        g.fill(x + 2, y, x + w - 2, y + h, WOOD);
        g.fill(x, y + 2, x + w, y + h - 2, WOOD);
        g.renderOutline(x + 2, y + 2, w - 4, h - 4, TRIM);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF123C34);
        g.fill(x + 4, y + 4, x + w - 4, y + 5, JADE);
    }
}
