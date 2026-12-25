package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuTableUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuUpdate;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.world.seat.SeatEntity;
import dev.gameplat.common.world.table.TableSeats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** 个人输入只读自己的快照。世界桌面另按维度和桌心索引，不能从附近桌面打开操作界面。 */
public final class DoudizhuClient {
    private record Location(ResourceLocation dimension, BlockPos center) {}

    private static final Map<Location, DoudizhuBoard> TABLES = new HashMap<>();
    static final MatchInput INPUT = new MatchInput();
    private static Optional<DoudizhuView> current = Optional.empty();

    private DoudizhuClient() {}

    public static Optional<DoudizhuView> current() { return current; }

    public static void accept(DoudizhuUpdate update) {
        INPUT.sync(current.orElse(null), update.view().orElse(null), update.open());
        current = update.view();
    }

    public static void acceptTable(DoudizhuTableUpdate update) {
        var key = new Location(update.dimension(), update.center().immutable());
        if (update.board().isPresent()) TABLES.put(key, update.board().get());
        else TABLES.remove(key);
    }

    static Optional<DoudizhuBoard> board(ResourceLocation dimension, BlockPos center) {
        return Optional.ofNullable(TABLES.get(new Location(dimension, center)));
    }

    public static void unload(ResourceLocation dimension) {
        TABLES.keySet().removeIf(key -> key.dimension().equals(dimension));
        if (current.filter(view -> view.board().dimension().equals(dimension)).isPresent()) dismiss();
    }

    public static void disconnect() {
        TABLES.clear();
        dismiss();
    }

    static void dismiss() {
        accept(new DoudizhuUpdate(Optional.empty(), false));
    }

    static Optional<DoudizhuView> visible(Minecraft mc) {
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) return Optional.empty();
        return current.filter(view -> view.board().dimension().equals(mc.level.dimension().location()))
                .filter(view -> view.self() < 0 || !view.points().isEmpty()
                        || mc.player.getVehicle() instanceof SeatEntity seat && !seat.isRemoved()
                        && TableSeats.ownerOf(mc.level, seat.chairPosition()).filter(view.board().center()::equals).isPresent());
    }

    public static boolean wantsScreen(Minecraft mc) {
        return visible(mc).filter(INPUT::pointer).isPresent();
    }

    public static void drawWaiting(Minecraft mc, GuiGraphics g) {
        visible(mc).filter(view -> view.self() >= 0 && !INPUT.pointer(view)).ifPresent(view ->
                MatchHud.draw(g, mc.font, view, INPUT, true));
    }
}
