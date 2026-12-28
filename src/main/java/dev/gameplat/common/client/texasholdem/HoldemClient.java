package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.client.input.ClientTableSeat;
import dev.gameplat.common.client.input.DecisionFold;
import dev.gameplat.common.client.input.TablePresentation;
import dev.gameplat.common.client.ring.DecisionBar;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemTableUpdate;
import dev.gameplat.common.game.texasholdem.network.HoldemUpdate;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class HoldemClient {
    private record Location(ResourceLocation dimension, BlockPos center) {}
    private static final Map<Location, HoldemState> TABLES = new HashMap<>();
    private static final DecisionFold FOLD = new DecisionFold();
    private static Optional<HoldemState> current = Optional.empty();
    private static boolean managing;

    private HoldemClient() {}

    public static Optional<HoldemState> current() { return current; }

    public static void receive(HoldemUpdate update) {
        var before = current.orElse(null);
        current = update.state();
        var s = current.orElse(null);
        if (s == null || s.self() < 0 || s.decision().isEmpty() && !s.canResume()) {
            FOLD.clear();
        } else {
            FOLD.sync(s.tableId(), s.roundId(), s.self(), s.decision().map(d -> d.id()).orElse(-1L));
            if (update.open()) FOLD.restore();
        }
        boolean same = before != null && s != null && before.self() == s.self()
                && before.tableId().equals(s.tableId()) && before.roundId().equals(s.roundId())
                && before.revision() == s.revision() && before.view().handNumber() == s.view().handNumber();
        managing = s != null && s.self() >= 0 && s.canClear() && !s.canResume() && s.decision().isEmpty()
                && s.view().score().isEmpty() && (update.open() || s.confirming() || managing && same);
    }

    public static void table(HoldemTableUpdate update) {
        var key = new Location(update.dimension(), update.center().immutable());
        update.state().ifPresentOrElse(s -> TABLES.put(key, s), () -> TABLES.remove(key));
    }

    public static Optional<HoldemState> publicAt(ResourceLocation dimension, BlockPos center) {
        return Optional.ofNullable(TABLES.get(new Location(dimension, center)));
    }

    public static void clear() {
        TABLES.clear();
        receive(new HoldemUpdate(Optional.empty(), false));
    }

    static Optional<HoldemState> visible(Minecraft mc) {
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) return Optional.empty();
        return current.filter(s -> {
            if (s.self() < 0) return ClientTableSeat.canManageOnFoot(mc, s.dimension(), s.center());
            if (s.view().score().isPresent() && !mc.player.isPassenger()) {
                return mc.level.dimension().location().equals(s.dimension());
            }
            return ClientTableSeat.mounted(mc, s.dimension(), s.center(), TexasHoldem.GAME);
        });
    }

    static boolean pointer(HoldemState s) {
        if (s.self() < 0) return s.canClear();
        return s.confirming() || managing || s.view().score().isPresent()
                || !FOLD.folded() && (s.canResume() || s.decision().isPresent());
    }

    static void fold() {
        managing = false;
        FOLD.fold();
    }

    public static TablePresentation presentation(Minecraft mc) {
        return visible(mc).map(s -> TablePresentation.match(TexasHoldem.GAME.id(), pointer(s),
                false, s.decision().isPresent())).orElse(TablePresentation.WORLD);
    }

    public static void drawWaiting(Minecraft mc, GuiGraphics g, int hudHeight) {
        visible(mc).filter(s -> s.self() >= 0 && !pointer(s)).ifPresent(s ->
                HoldemHud.draw(g, mc.font, s, DecisionBar.hudInset(g.guiHeight(), hudHeight), FOLD.folded()));
    }
}
