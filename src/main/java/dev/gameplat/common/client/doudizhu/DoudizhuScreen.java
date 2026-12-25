package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.TableInput;
import dev.gameplat.common.client.doudizhu.MatchLayout.Box;
import dev.gameplat.common.client.ui.UiButton;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.network.Management;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.round.Action;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.client.doudizhu.MatchHud.text;
import static dev.gameplat.common.game.doudizhu.network.Management.*;

/** 仅在有决策、手动管理或结算时接管输入。所有实际牌局变更等待服务端回包。 */
public final class DoudizhuScreen extends Screen {
    @FunctionalInterface
    public interface SendAction { void send(DoudizhuView view, Action action, List<PokerCard> cards); }
    @FunctionalInterface
    public interface Manage { void send(DoudizhuView view, Management kind, int seat); }

    private record Button(Box bounds, Runnable click) {}

    private final TableInput input = new TableInput();
    private final MatchInput match = DoudizhuClient.INPUT;
    private final SendAction action;
    private final Manage manage;
    private final List<Button> buttons = new ArrayList<>();
    private DoudizhuView shown;
    private long lastClick = Long.MIN_VALUE;
    private int mouseX, mouseY;

    public DoudizhuScreen(SendAction action, Manage manage) {
        super(Component.translatable("game.pekora_game_plat.doudizhu"));
        this.action = action;
        this.manage = manage;
    }

    public long lastLeftClick() { return lastClick; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() { input.tick(minecraft); }
    @Override public void mouseMoved(double x, double y) { input.move(minecraft, width, height, x, y); }
    @Override public boolean mouseReleased(double x, double y, int button) { input.release(minecraft, button); return true; }

    @Override
    protected void init() {
        shown = null;
        input.init(minecraft);
    }

    @Override
    public void removed() {
        input.releaseCursor(minecraft);
        buttons.clear();
        shown = null;
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float partialTick) {
        buttons.clear();
        shown = DoudizhuClient.visible(minecraft).filter(match::pointer).orElse(null);
        if (shown == null) return;
        mouseX = input.looking() ? -1 : x;
        mouseY = input.looking() ? -1 : y;
        if (!shown.points().isEmpty()) {
            settlement(g, shown);
            return;
        }
        if (shown.self() >= 0) MatchHud.draw(g, font, shown, match, false);
        if (match.menu()) {
            if (match.confirmation() != null) confirmation(g, shown, match.confirmation());
            else menu(g, shown);
            return;
        }
        button(g, new Box(width - 75, 45, 68, 20), text("menu"), UiButton.SECONDARY, true, match::openMenu);
        decisions(g, shown);
    }

    private void decisions(GuiGraphics g, DoudizhuView view) {
        var layout = new MatchLayout(width, height);
        if (view.canResume()) {
            button(g, layout.action(1, 0), text("resume"), UiButton.PRIMARY, true,
                    () -> manage.send(view, RESUME, -1));
            return;
        }
        var choices = MatchInput.choices(view);
        int count = choices.size() + (choices.contains(Action.PLAY) ? 1 : 0);
        int index = 0;
        for (var choice : choices) {
            boolean play = choice == Action.PLAY;
            if (play) {
                button(g, layout.action(count, index++), text("reset"), UiButton.SECONDARY,
                        !match.selected().isEmpty(), match::clear);
            }
            var style = index == count - 1 ? UiButton.PRIMARY : UiButton.SECONDARY;
            button(g, layout.action(count, index++), text(choice.name()), style, !play || match.canPlay(view),
                    () -> action.send(view, choice, play ? match.selected() : List.of()));
        }
    }

    private void button(GuiGraphics g, Box box, Component label, UiButton style, boolean enabled, Runnable handler) {
        style.draw(g, font, label, box.x(), box.y(), box.w(), box.h(), enabled, box.contains(mouseX, mouseY));
        if (enabled) buttons.add(new Button(box, handler));
    }

    private void menu(GuiGraphics g, DoudizhuView view) {
        int count = view.replacements().size() + (view.canYield() ? 1 : 0) + (view.canClear() ? 1 : 0) + 1;
        int x = width / 2 - 87, h = 35 + count * 24, y = (height - h) / 2;
        UiFrame.LINEN.draw(g, x - 10, y, 194, h);
        UiText.title(g, font, text("menu"), x, y + 10, 174);
        y += 26;
        for (int seat : view.replacements()) {
            button(g, new Box(x, y, 174, 20), text("take_over", target(view, seat)), UiButton.PRIMARY, true,
                    () -> match.confirm(TAKE_OVER, seat));
            y += 24;
        }
        if (view.canYield()) {
            button(g, new Box(x, y, 174, 20), text("yield"), UiButton.DANGER, true,
                    () -> match.confirm(YIELD, -1));
            y += 24;
        }
        if (view.canClear()) {
            button(g, new Box(x, y, 174, 20), text("clear"), UiButton.DANGER, true,
                    () -> match.confirm(CLEAR, -1));
            y += 24;
        }
        button(g, new Box(x, y, 174, 20), text("back"), UiButton.SECONDARY, true, () -> back(view));
    }

    private String target(DoudizhuView view, int seat) {
        return view.board().seats().stream().filter(s -> s.id() == seat).findFirst().map(MatchHud::name)
                .orElseThrow();
    }

    private void confirmation(GuiGraphics g, DoudizhuView view, MatchInput.Confirmation pending) {
        int x = width / 2 - 128, y = height / 2 - 42;
        UiFrame.LINEN.draw(g, x, y, 256, 84);
        var question = pending.kind() == TAKE_OVER ? text("confirm_take_over", target(view, pending.seat()))
                : text("confirm_" + pending.kind().name());
        g.drawWordWrap(font, question, x + 13, y + 14, 230, UiText.INK);
        button(g, new Box(x + 19, y + 52, 104, 20), text("cancel"), UiButton.SECONDARY, true, match::cancel);
        button(g, new Box(x + 133, y + 52, 104, 20), text("confirm"), UiButton.DANGER, true, () -> {
            manage.send(view, pending.kind(), pending.seat());
            // 接替挂载可能被保护模组拒绝，等本人视图到达再切换界面。
            if (view.self() < 0) match.cancel();
            else match.closeMenu();
        });
    }

    private void settlement(GuiGraphics g, DoudizhuView view) {
        int x = width / 2 - 114, y = height / 2 - 67;
        UiFrame.LINEN.draw(g, x, y, 228, 134);
        boolean won = view.points().getOrDefault(view.self(), 0) > 0;
        UiText.title(g, font, text(won ? "win" : "loss", view.board().multiplier()), x, y + 13, 228);
        int row = y + 36;
        for (var seat : view.board().seats()) {
            int points = view.points().get(seat.id());
            String name = seat.id() == view.self() ? text("self").getString() : MatchHud.name(seat);
            g.drawString(font, UiText.fit(font, name, 99), x + 15, row, UiText.INK, false);
            g.drawString(font, MatchHud.role(view.board(), seat.id()), x + 118, row, UiText.MUTED, false);
            String value = (points > 0 ? "+" : "") + points;
            g.drawString(font, value, x + 210 - font.width(value), row, points > 0 ? 0xFF2C6931 : UiText.RED, false);
            row += 19;
        }
        button(g, new Box(x + 55, y + 100, 118, 22), text("return"), UiButton.PRIMARY, true, () -> back(view));
    }

    private void back(DoudizhuView view) {
        if (match.confirmation() != null) match.cancel();
        else if (!view.points().isEmpty() || view.self() < 0) {
            if (!view.points().isEmpty()) ClientRoom.returnToTable(view.board().tableId());
            manage.send(view, CLOSE, -1);
            DoudizhuClient.dismiss();
            minecraft.setScreen(null);
        } else if (match.menu()) match.closeMenu();
        else if (!match.selected().isEmpty()) match.clear();
        else minecraft.setScreen(new PauseScreen(true));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            DoudizhuClient.visible(minecraft).ifPresent(this::back);
            shown = null;
            return true;
        }
        return input.openVanillaScreen(minecraft, key, scan) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (input.consume(minecraft, x, y, button)) return true;
        // 新决策到达但尚未绘制时，不能把上一个按钮的点击送到新决策或新的确认框。
        if (shown == null || DoudizhuClient.visible(minecraft).filter(shown::equals).isEmpty()) return true;
        var view = shown;
        shown = null;
        long now = Util.getMillis();
        boolean repeated = now < lastClick + 250;
        lastClick = now;
        for (var entry : buttons) {
            if (entry.bounds().contains(x, y)) {
                if (!repeated || match.confirmation() == null) entry.click().run();
                return true;
            }
        }
        if (!match.menu() && view.actions().contains(Action.PLAY)) {
            new MatchLayout(width, height).hit(view.hand(), match, x, y).ifPresent(card -> match.toggle(view, card));
        }
        return true;
    }
}
