package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.network.update.OutsideManagement;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;

import java.util.Optional;
import java.util.UUID;

/** 网络出口最后一次核对接收者。附近玩家的公开桌面由独立通道同步。 */
public final class CardUpdates {
    private CardUpdates() {}

    public static Optional<ColorCardsUpdate> next(Optional<ColorCardsSnapshot> current, Optional<OutsideManagement> access,
                                                  ColorCardsUpdate previous, Panel panel, UUID viewer, boolean mounted) {
        if (mounted && current.filter(view -> participant(view, viewer)).isPresent()) {
            if (panel == Panel.KEEP && previous != null && current.get().sameSyncState(previous.snapshot().orElse(null))) {
                return Optional.empty();
            }
            return Optional.of(new ColorCardsUpdate(current, panel));
        }
        if (!mounted && access.isPresent()) {
            if (previous != null && previous.management().equals(access)) return Optional.empty();
            return Optional.of(new ColorCardsUpdate(Optional.empty(), Panel.CLOSE, access));
        }
        // 无权或离开时只清一次缓存，路过的玩家不收空包。
        return previous == null ? Optional.empty() : Optional.of(new ColorCardsUpdate(Optional.empty(), Panel.CLOSE));
    }

    public static ColorCardsUpdate reply(Optional<ColorCardsSnapshot> current, UUID viewer, boolean mounted) {
        var visible = current.filter(view -> mounted && participant(view, viewer));
        return new ColorCardsUpdate(visible, visible.isPresent() ? Panel.KEEP : Panel.CLOSE);
    }

    private static boolean participant(ColorCardsSnapshot view, UUID viewer) {
        if (view.settlement().isPresent()) {
            return view.settlement().get().entries().stream().anyMatch(entry -> viewer.equals(entry.player()));
        }
        return view.personal().filter(personal -> view.seats().stream().anyMatch(seat ->
                seat.seat() == personal.seat() && seat.playerId().filter(viewer::equals).isPresent())).isPresent();
    }
}
