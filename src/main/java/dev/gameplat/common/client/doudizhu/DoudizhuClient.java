package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.ClientTabletops;
import dev.gameplat.common.client.doudizhu.audio.PokerAudio;
import dev.gameplat.common.client.input.CardShortcut;
import dev.gameplat.common.client.input.ClientTableSeat;
import dev.gameplat.common.client.input.TablePresentation;
import dev.gameplat.common.client.input.TableRecenter;
import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** 个人输入只读自己的快照。世界桌面另按维度和桌心索引，不能从附近桌面打开操作界面。 */
public final class DoudizhuClient {
    static final MatchInput INPUT = new MatchInput();
    private static Optional<DoudizhuView> current = Optional.empty();

    private static long seatedSince;
    private static long secondStartedAt;

    static long secondStartedAt() { return secondStartedAt; }

    private DoudizhuClient() {}

    static long seatedSince() { return seatedSince; }

    public static Optional<DoudizhuView> current() { return current; }

    public static void accept(DoudizhuUpdate update) {
        PokerAudio.personal(current.orElse(null), update.view().orElse(null));
        INPUT.sync(current.orElse(null), update.view().orElse(null), update.open());
        var next = update.view().orElse(null);
        long now = Util.getMillis();
        secondStartedAt = now - update.elapsedInSecond();
        if (next == null || current.isEmpty() || current.get().self() != next.self()
                || !PokerTabletop.sameRound(current.get().board(), next.board())) seatedSince = now;
        current = update.view();
        if (current.isEmpty()) {
            AIM.cancel();
            endInspect();
        }
    }

    public static void acceptTable(DoudizhuTableUpdate update) {
        ClientTabletops.receivePoker(update);
    }

    static Optional<DoudizhuBoard> board(ResourceLocation dimension, BlockPos center) {
        return ClientTabletops.pokerAt(dimension, center).map(PokerTabletop::board);
    }

    public static void unload(ResourceLocation dimension) {
        ClientTabletops.unloadPoker(dimension);
        PokerAudio.clear();
        if (current.filter(view -> view.board().dimension().equals(dimension)).isPresent()) dismiss();
    }

    public static void disconnect() {
        ClientTabletops.clearPoker();
        PokerAudio.clear();
        dismiss();
    }

    static void dismiss() {
        accept(new DoudizhuUpdate(Optional.empty(), false));
    }

    static Optional<DoudizhuView> visible(Minecraft mc) {
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) return Optional.empty();
        return current.filter(view -> {
            var board = view.board();
            if (view.self() < 0) return ClientTableSeat.canManageOnFoot(mc, board.dimension(), board.center());
            // 本人的结算可以在起身后看完，但不能遮住后来坐下的另一桌。
            if (!view.points().isEmpty() && !mc.player.isPassenger()) {
                return board.dimension().equals(mc.level.dimension().location());
            }
            return ClientTableSeat.mounted(mc, board.dimension(), board.center(), Doudizhu.GAME);
        });
    }

    public static TablePresentation presentation(Minecraft mc) {
        return visible(mc).map(view -> TablePresentation.match(Doudizhu.GAME.id(), INPUT.pointer(view),
                !INPUT.menu() && view.self() >= 0 && view.points().isEmpty(), view.timedDecision()))
                .orElse(TablePresentation.WORLD);
    }

    private static final TableRecenter AIM = new TableRecenter();

    public static boolean canRecenter(Minecraft mc) {
        return (mc.screen == null || mc.screen instanceof DoudizhuScreen) && mc.getOverlay() == null
                && mc.isWindowActive() && !INPUT.menu()
                && visible(mc).filter(v -> v.self() >= 0 && v.points().isEmpty()).isPresent();
    }

    public static boolean recenter(Minecraft mc) {
        if (!canRecenter(mc)) return false;
        var board = current.orElseThrow().board();
        AIM.start(mc, board.tableId(), board.roundId(), () -> center(board));
        return true;
    }

    public static void updateAim(Minecraft mc) {
        if (!AIM.active()) return;
        if (!canRecenter(mc)) {
            AIM.cancel();
            return;
        }
        var board = current.orElseThrow().board();
        AIM.update(mc, board.tableId(), board.roundId(), () -> center(board));
    }

    private static Optional<Vec3> center(DoudizhuBoard board) {
        return board(board.dimension(), board.center()).filter(b -> PokerTabletop.sameRound(b, board))
                .map(b -> Vec3.atCenterOf(b.center()).add(0, 7.0 / 16, 0));
    }

    private static Integer inspectKey;

    public static boolean canInspect(Minecraft mc) {
        return mc.screen == null && mc.getOverlay() == null && mc.isWindowActive()
                && visible(mc).filter(INPUT::canInspect).isPresent();
    }

    public static boolean startInspect(Minecraft mc, int code) {
        if (!canInspect(mc)) return false;
        inspectKey = code;
        INPUT.inspect(true);
        return true;
    }

    static void endInspect() {
        inspectKey = null;
        INPUT.inspect(false);
    }

    public static void releaseInspect(int code) {
        if (inspectKey != null && inspectKey == code) endInspect();
    }

    public static void checkFocus(Minecraft mc) {
        if (!mc.isWindowActive() || mc.getOverlay() != null
                || mc.screen != null && !(mc.screen instanceof DoudizhuScreen)) {
            INPUT.cancelDrag();
            endInspect();
        } else if (inspectKey != null && (!INPUT.inspecting()
                || !CardShortcut.stillHeld(mc.getWindow().getWindow(), inspectKey))) {
            endInspect();
        }
    }

    public static boolean wantsScreen(Minecraft mc) {
        return visible(mc).filter(INPUT::pointer).isPresent();
    }

    public static void drawWaiting(Minecraft mc, GuiGraphics g, int hudHeight) {
        visible(mc).filter(view -> view.self() >= 0 && !INPUT.pointer(view)).ifPresent(view ->
                MatchHud.draw(g, mc.font, view, INPUT, MatchLayout.waiting(g.guiWidth(), g.guiHeight(), hudHeight), -1, -1));
    }
}
