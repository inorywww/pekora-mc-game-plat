package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.colorcards.input.CardPressGuard;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout;
import dev.gameplat.common.client.colorcards.screen.OutsideManagementScreen;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest;
import dev.gameplat.common.game.colorcards.network.request.ColorCardsManageRequest.Kind;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.forge.network.ColorCardsNetwork;
import dev.gameplat.forge.network.RoomNetwork;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.util.EnumSet;

import static dev.gameplat.devpair.trio.TrioRun.*;

/** C 端从收到的最小授权构造请求。屏障只标记步骤，不在进程间传席位、授权或手牌。 */
final class ManagementClient {
    private static final Logger LOG = LogUtils.getLogger();
    private static final EnumSet<ManagementStep> clicked = EnumSet.noneOf(ManagementStep.class);
    private static final EnumSet<ManagementStep> sent = EnumSet.noneOf(ManagementStep.class);
    private static OutsideManagement prior;
    private static boolean leaked;
    private static OutsideManagementScreen presented;
    private static int clicks;

    private ManagementClient() {}

    static void rendered(OutsideManagementScreen screen) {
        var mc = Minecraft.getInstance();
        if (mc.isWindowActive() && mc.getOverlay() == null) presented = screen;
    }

    static void receive(CardDelivery delivery) {
        if (delivery.update().snapshot().isPresent() && !sent.contains(ManagementStep.TAKE_OVER)) leaked = true;
        if (delivery.update().management().isPresent() && !clicked.contains(ManagementStep.CANCEL)) leaked = true;
    }

    static void tick(Minecraft mc) {
        if (leaked) throw new IllegalStateException("Unexpected delivery before access or takeover");
        var step = ManagementStep.valueOf(read("gf1"));
        var view = ClientColorCards.current().orElse(null);
        if (step == ManagementStep.RESTART && !ROLE.equals("c")) {
            if (view == null || view.settlement().isEmpty()) return;
            if (ClientColorCards.hasVisibleSettlement()) {
                ClientColorCards.dismissSettlement();
                ClientRoom.returnToTable(view.tableId());
            }
            var room = ClientRoom.current().orElse(null);
            if (room != null && room.members().size() == 2 && (room.action() == RoomView.Action.READY
                    || room.action() == RoomView.Action.START) && sent.add(step)) RoomNetwork.sendAction(room);
            return;
        }
        if (step == ManagementStep.YIELD && ROLE.equals("b") && view != null
                && view.manage().canYield() && sent.add(step)) {
            ColorCardsNetwork.sendManage(ColorCardsManageRequest.from(view, Kind.YIELD, -1));
        }
        var table = ClientTabletops.at(mc.level.dimension().location(), CENTER);
        var access = ClientColorCards.management().orElse(null);
        if (step == ManagementStep.CHECK) {
            if (view != null || access != null || table.isPresent() || has("clean-" + ROLE)) return;
            if (ROLE.equals("b") ? mc.player.isPassenger() || ClientRoom.current().isPresent()
                    : ClientRoom.current().filter(room -> room.members().size() == 2).isEmpty()) return;
            mark("clean-" + ROLE, true);
            return;
        }
        if (!ROLE.equals("c")) return;
        switch (step) {
            case CANCEL, LEAVE, TAKE_OVER -> {
                if (table.isEmpty() || sent.contains(step)) break;
                if (MANAGEMENT_UI && (!mc.isWindowActive() || mc.getOverlay() != null)) return;
                if (clicked.add(step)) {
                    // 先重发上一次已失效的确认。若旧令牌复活，此次应收到的最小授权就无法到达。
                    if (prior != null) ColorCardsNetwork.sendManage(takeover(prior));
                    inspect(mc, true);
                    return;
                }
                if (access == null) return;
                if (access.canClear() || access.seats().size() != 1
                        || !access.roundId().equals(table.get().roundId())
                        || prior != null && prior.accessId().equals(access.accessId())) {
                    throw new IllegalStateException("Invalid management grant");
                }
                if (MANAGEMENT_UI && !clickMenu(mc, step)) return;
                prior = access;
                sent.add(step);
                switch (step) {
                    case CANCEL -> {
                        if (!MANAGEMENT_UI && ClientColorCards.closeManagement(access)) {
                            ColorCardsNetwork.sendManage(ColorCardsManageRequest.from(access, Kind.CLOSE_ACCESS, -1));
                        }
                        mark("cancel-access", true);
                    }
                    case LEAVE -> mark("leave-access", true);
                    case TAKE_OVER -> {
                        if (!MANAGEMENT_UI) ColorCardsNetwork.sendManage(takeover(access));
                    }
                }
                LOG.info("[GF1] {} one vacant seat, no outside clear", step);
            }
            case OUT_OF_RANGE -> {
                if (access == null && table.isEmpty() && !(mc.screen instanceof OutsideManagementScreen)
                        && sent.add(step)) mark("left-access", true);
            }
            case RETURN -> {
                if (!mc.player.isPassenger() && view == null && clicked.add(step)) inspect(mc, false);
            }
            case CLEAR -> {
                if (view != null && view.manage().canClear() && sent.add(step)) {
                    ColorCardsNetwork.sendManage(ColorCardsManageRequest.from(view, Kind.CLEAR, -1));
                }
            }
        }
        if ((step == ManagementStep.TAKE_OVER && sent.contains(step) || step == ManagementStep.RETURN && clicked.contains(step))
                && view != null && view.personal().isPresent() && mc.player.getVehicle() instanceof SeatEntity
                && access == null && !has(step + "-seated")) {
            if (view.personal().get().seat() != prior.seats().get(0).id()) throw new IllegalStateException("Wrong seat");
            mark(step + "-seated", true);
        }
    }

    /** 每次点击都要等实际画面渲染，避免同一帧或双击穿过确认框。 */
    private static boolean clickMenu(Minecraft mc, ManagementStep step) {
        if (!(mc.screen instanceof OutsideManagementScreen screen) || screen != presented
                || Util.getMillis() < screen.lastLeftClick() + CardPressGuard.DOUBLE_CLICK_MS) return false;
        presented = null;
        if (step == ManagementStep.LEAVE) return true;
        String name = "GF1_" + step + "_" + clicks + ".png";
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> LOG.info("[GF1] FRAME {}", name));
        int x = screen.width / 2, y = screen.height / 2;
        if (clicks == 1) {
            var box = ColorCardsUiLayout.confirmBox(screen.width, screen.height);
            var button = step == ManagementStep.CANCEL ? box.cancelButton() : box.confirmButton();
            x = button.x() + button.width() / 2;
            y = button.y() + button.height() / 2;
        } else if (clicks == 2) {
            // 本例仅有接替和关闭两行。第一行覆盖屏幕中心，返回主菜单后点下一行。
            y += ColorCardsUiLayout.BUTTON_HEIGHT + 4;
        }
        long before = screen.lastLeftClick();
        screen.mouseClicked(x, y, 0);
        screen.mouseReleased(x, y, 0);
        if (screen.lastLeftClick() == before) throw new IllegalStateException("Ignored click " + name);
        boolean done = ++clicks == (step == ManagementStep.CANCEL ? 3 : 2);
        if (done != (mc.screen == null) || done != ClientColorCards.management().isEmpty()) {
            throw new IllegalStateException("Wrong screen or grant after " + name);
        }
        if (done) clicks = 0;
        return done;
    }

    private static ColorCardsManageRequest takeover(OutsideManagement access) {
        return ColorCardsManageRequest.from(access, Kind.TAKE_OVER, access.seats().get(0).id());
    }

    private static void inspect(Minecraft mc, boolean sneak) {
        var player = mc.player;
        if (sneak) player.connection.send(new ServerboundPlayerCommandPacket(player, Action.PRESS_SHIFT_KEY));
        var hit = new BlockHitResult(Vec3.atCenterOf(CENTER), Direction.UP, CENTER, false);
        mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        if (sneak) player.connection.send(new ServerboundPlayerCommandPacket(player, Action.RELEASE_SHIFT_KEY));
    }
}
