package dev.gameplat.scene.holdem;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** 仅控制观看进度和座位，没有真实下注。 */
final class Preview extends Screen {
    private int players = 2;
    private boolean paused;
    private long last;
    private int time;
    DemoFrame frame;
    boolean worldDrawn;
    boolean hudDrawn;

    Preview() {
        super(Component.literal("德州扑克 · 长桌预览"));
    }

    @Override public boolean isPauseScreen() { return false; }

    void sample(int n, int ms) {
        worldDrawn = hudDrawn = false;
        frame = Samples.at(n, Pavilion.requested, ms);
    }

    void play() {
        long now = Util.getMillis();
        if (!paused && last != 0) time = (int) ((time + now - last) % Samples.duration(players));
        last = now;
        sample(players, time);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (frame == null) return;
        g.pose().pushPose();
        g.pose().scale(width / 640f, height / 360f, 1);
        int x = mouseX * 640 / width;
        int y = mouseY * 360 / height;
        if (SettlementPreview.ENABLED) {
            boolean film = !HoldemClient.MANUAL;
            new SettlementHud(g, SettlementPreview.play).draw(film ? SettlementPreview.mouseX : x,
                    film ? SettlementPreview.mouseY : y, film);
            g.pose().popPose();
            hudDrawn = true;
            return;
        }
        if (!HoldemClient.MANUAL) {
            x = frame.ms() < 2000 ? 87 : -1;
            y = 149;
        }
        Hud.draw(g, frame, x, y);
        String angle = switch (frame.viewer()) {
            case 5 -> "长边";
            case 3 -> "端位";
            default -> "斜角";
        };
        Hud.frame(g, 480, 6, 150, 59);
        Hud.center(g, "演示  /  " + frame.seats().size() + " 人  /  " + angle, 555, 13, Hud.GOLD);
        Hud.center(g, "1 长边   2 端位   3 斜角", 555, 26, Hud.CREAM);
        Hud.center(g, "Tab 换牌例   R 重播", 555, 38, Hud.CREAM);
        Hud.center(g, "空格" + (paused ? "继续" : "暂停") + "   Esc 退出", 555, 50, Hud.MINT);
        g.fill(485, 61, 485 + 140 * frame.ms() / frame.duration(), 62, Hud.GOLD);
        g.pose().popPose();
        hudDrawn = true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (!SettlementPreview.ENABLED) return super.mouseClicked(x, y, button);
        return button == 0 && SettlementHud.inside(x * 640 / width, y * 360 / height)
                && SettlementPreview.play.click();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!HoldemClient.MANUAL) return true;
        if (SettlementPreview.ENABLED) {
            var play = SettlementPreview.play;
            if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_3) SettlementPreview.select(key - GLFW.GLFW_KEY_1);
            else if (key == GLFW.GLFW_KEY_R) SettlementPreview.select(play.scene.ordinal());
            else if (key == GLFW.GLFW_KEY_ESCAPE) {
                if (!play.escape()) minecraft.stop();
            } else return false;
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_1 -> Pavilion.requested = 5;
            case GLFW.GLFW_KEY_2 -> Pavilion.requested = 3;
            case GLFW.GLFW_KEY_3 -> Pavilion.requested = 6;
            case GLFW.GLFW_KEY_TAB -> {
                players = players == 2 ? 8 : players == 8 ? 4 : 2;
                time = 0;
                paused = false;
            }
            case GLFW.GLFW_KEY_R -> { time = 0; paused = false; }
            case GLFW.GLFW_KEY_SPACE -> paused = !paused;
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT -> {
                paused = true;
                time = Math.floorMod(time + (key == GLFW.GLFW_KEY_LEFT ? -200 : 200), Samples.duration(players));
            }
            case GLFW.GLFW_KEY_ESCAPE -> minecraft.stop();
            default -> { return false; }
        }
        last = 0;
        return true;
    }
}
