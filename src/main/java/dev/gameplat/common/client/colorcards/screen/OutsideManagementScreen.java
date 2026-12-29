package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.Button;
import dev.gameplat.common.client.input.ClientTableSeat;
import dev.gameplat.common.client.input.TableScreen;
import dev.gameplat.common.client.ui.UiFrame;
import dev.gameplat.common.client.ui.UiText;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** 局外操作只接收授权按钮，既不挂载对局 HUD，也不接管桌游快捷键。 */
public final class OutsideManagementScreen extends TableScreen {
    private final OutsideManagement view;
    private final OutsideMenu menu;
    private final Consumer<ColorCardsManageRequest> send;

    private OutsideManagementScreen(OutsideManagement view, Consumer<ColorCardsManageRequest> send) {
        super(Component.translatable("gui.pekora_game_plat.color_cards.manage_table"));
        this.view = view;
        this.menu = new OutsideMenu(view);
        this.send = send;
    }

    public static void sync(Minecraft mc, Consumer<ColorCardsManageRequest> send) {
        var access = ClientColorCards.management().orElse(null);
        var screen = mc.screen instanceof OutsideManagementScreen outside ? outside : null;
        if (access != null && (!reachable(mc, access) || mc.screen != null && screen == null)) {
            // 玩家已打开背包、聊天或其他桌子的界面，不在其关闭后补弹。
            if (ClientColorCards.closeManagement(access) && mc.getConnection() != null) {
                send.accept(ColorCardsManageRequest.from(access, ColorCardsManageRequest.Kind.CLOSE_ACCESS, -1));
            }
            access = null;
        }
        if (screen != null && !screen.view.equals(access)) mc.setScreen(null);
        if (access != null && mc.screen == null && mc.isWindowActive() && mc.getOverlay() == null) {
            mc.setScreen(new OutsideManagementScreen(access, send));
        }
    }

    private static boolean reachable(Minecraft mc, OutsideManagement view) {
        return ClientTableSeat.canManageOnFoot(mc, view.dimension(), view.center());
    }

    private boolean active() {
        return foreground()
                && ClientColorCards.management().filter(view::equals).isPresent() && reachable(minecraft, view);
    }

    @Override
    protected void interrupted() {
        menu.invalidate();
    }

    @Override
    protected void init() {
        super.init();
        menu.invalidate();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!active()) return;
        if (menu.pending() != null) {
            ManagePanel.drawConfirmation(font, width, height, g, menu.pending(), name(menu.pending()), mouseX, mouseY);
        } else {
            var box = menu.layout(width, height);
            UiFrame.LINEN.draw(g, box.left(), box.top(), box.width(), box.height());
            UiFrame.stitches(g, box.left(), box.top() + 6, box.width());
            UiText.title(g, font, title, box.left(), box.top() + 11, box.width());
            for (Button row : box.buttons()) {
                ScreenStyle.drawButton(font, g, row, ScreenStyle.manageLabel(row, name(row)), row.contains(mouseX, mouseY));
            }
        }
        menu.presented();
    }

    private String name(Button button) {
        for (var seat : view.seats()) {
            if (seat.id() != button.targetSeat()) continue;
            return seat.name().isEmpty() ? Component.translatable("gui.pekora_game_plat.color_cards.seat_vacant")
                    .getString() + " " + seat.number() : seat.name();
        }
        return "";
    }

    @Override
    protected boolean onClick(double x, double y, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && active()) {
            menu.press(width, height, x, y, Util.getMillis()).ifPresent(press ->
                    armButton(press, (upX, upY) -> release(press, upX, upY)));
        }
        return true;
    }

    private void release(OutsideMenu.Press press, double x, double y) {
        if (!active()) return;
        menu.release(press, width, height, x, y, Util.getMillis()).ifPresent(request -> {
            send.accept(request);
            minecraft.setScreen(null);
        });
    }

    @Override
    public void onClose() {
        if (menu.pending() != null) menu.back();
        else super.onClose();
    }

    @Override
    public void removed() {
        // 接替、清空已消耗授权，关闭时不重复上报。
        if (minecraft.getConnection() != null) menu.close().ifPresent(send);
    }
}
