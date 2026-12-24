package dev.gameplat.common.game.colorcards.sync;

import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate;
import dev.gameplat.common.game.colorcards.network.update.ColorCardsUpdate.Panel;
import dev.gameplat.common.game.colorcards.network.update.SpectatorResult;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;

import java.util.Optional;
import java.util.UUID;

/** 在编码前区分参与者和本局旁观者。未订阅时不主动发送空包。 */
public final class CardUpdates {
    private CardUpdates() {}

    public static Optional<ColorCardsUpdate> next(Optional<ColorCardsSnapshot> current, ColorCardsSnapshot previous,
                                                  Panel panel, UUID viewer, boolean mounted) {
        if (current.isEmpty()) return close(previous);
        var view = current.get();
        if (view.settlement().isPresent() && !participant(view, viewer, mounted)) {
            var result = SpectatorResult.from(view);
            if (mounted || !result.follows(previous)) return close(previous);
            return Optional.of(new ColorCardsUpdate(Optional.empty(), Panel.CLOSE, Optional.of(result)));
        }
        if (panel == Panel.KEEP && view.sameSyncState(previous)) return Optional.empty();
        return Optional.of(new ColorCardsUpdate(current, panel));
    }

    public static ColorCardsUpdate reply(Optional<ColorCardsSnapshot> current, UUID viewer, boolean mounted) {
        var visible = current.filter(s -> s.settlement().isEmpty() || participant(s, viewer, mounted));
        return new ColorCardsUpdate(visible, visible.isPresent() ? Panel.KEEP : Panel.CLOSE);
    }

    private static boolean participant(ColorCardsSnapshot view, UUID viewer, boolean mounted) {
        return mounted && view.settlement().orElseThrow().entries().stream()
                .anyMatch(entry -> viewer.equals(entry.player()));
    }

    private static Optional<ColorCardsUpdate> close(ColorCardsSnapshot previous) {
        return previous == null ? Optional.empty() : Optional.of(new ColorCardsUpdate(Optional.empty(), Panel.CLOSE));
    }
}
