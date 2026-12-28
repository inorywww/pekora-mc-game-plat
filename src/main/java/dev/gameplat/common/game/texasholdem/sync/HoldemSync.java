package dev.gameplat.common.game.texasholdem.sync;

import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.network.HoldemUpdate;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.world.room.HoldemPanels;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.Presence;
import dev.gameplat.engine.games.texasholdem.betting.BetDecision;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Optional;
import java.util.UUID;

public final class HoldemSync {
    private HoldemSync() {}

    public static HoldemState board(ResourceLocation dimension, BlockPos center, HoldemSession session) {
        return state(dimension, center, session, null, false, Optional.empty());
    }

    static HoldemState state(ResourceLocation dimension, BlockPos center, HoldemSession session,
                             UUID participant, boolean personal, Optional<Long> confirmation) {
        var match = session.match();
        var names = new HashMap<Integer, String>();
        for (var m : session.members()) names.put(m.seatId(), session.names().get(m.playerId()));
        int self = participant == null ? -1 : session.seatOf(participant).orElseThrow();
        var decision = self == -1 ? Optional.<BetDecision>empty() : match.decisionFor(self);
        int actor = decision.map(BetDecision::seat).orElseGet(() -> match.actor().orElse(-1));
        long millis = Math.max(match.remainingMillis(), match.resultRemainingMillis());
        return new HoldemState(dimension, center, session.tableId(), session.roundId(), match.viewFor(participant),
                names, self, actor, (int) ((millis + 999) / 1000), session.paused(),
                self >= 0 && session.paused(), personal && session.isActive() && match.finalScore().isEmpty(),
                personal ? confirmation.orElse(session.revision()) : 0,
                decision.isPresent() ? session.token() : 0, decision, confirmation.isPresent(), session.motion());
    }

    private static Optional<HoldemState> project(ServerPlayer player, TableBlockEntity table, HoldemSession session) {
        UUID participant = null;
        if (player.isPassenger()) {
            if (!HoldemPanels.mounted(player, table, session)) return Optional.empty();
            int seat = session.seatOf(player.getUUID()).orElseThrow();
            if (session.isActive() && (session.presence(seat).orElse(null) != Presence.SEATED
                    || !session.controls().allowsPlayer(seat, player.getUUID()))) return Optional.empty();
            participant = player.getUUID();
        }
        Optional<Long> confirmation = session.match().finalScore().isEmpty()
                ? HoldemPanels.nonce(player, session) : Optional.empty();
        return Optional.of(state(player.level().dimension().location(), table.getBlockPos(), session,
                participant, true, confirmation));
    }

    public static HoldemUpdate current(ServerPlayer player) {
        var table = HoldemPanels.current(player).orElse(null);
        var session = table == null ? null : table.latestSession(HoldemSession.class).orElseThrow();
        var state = session == null ? Optional.<HoldemState>empty() : project(player, table, session);
        if (state.isEmpty()) {
            HoldemPanels.forget(player);
            return new HoldemUpdate(state, false);
        }
        return new HoldemUpdate(state, HoldemPanels.consumeOpen(player, session.roundId()), session.time());
    }

    static boolean accepts(HoldemState view, HoldemRequest request) {
        if (!view.dimension().equals(request.dimension()) || !view.center().equals(request.center())
                || !view.tableId().equals(request.tableId()) || !view.roundId().equals(request.roundId())) return false;
        if (request.kind() == HoldemRequest.Kind.BET) {
            return view.self() >= 0 && view.token() == request.token() && view.decision()
                    .filter(d -> d.accepts(request.action(), request.target())).isPresent();
        }
        if (view.revision() != request.token()) return false;
        return switch (request.kind()) {
            case CLEAR -> view.canClear() && !view.confirming();
            case CONFIRM_CLEAR -> view.canClear() && view.confirming();
            case RESUME -> view.canResume() && !view.confirming();
            case CLOSE -> true;
            case BET -> false;
        };
    }

    public static void handle(ServerPlayer player, HoldemRequest request) {
        // 不按包内坐标加载世界。每次都从服务端当前坐骑或已授权的清空菜单反查。
        var table = HoldemPanels.current(player).orElse(null);
        if (table == null) return;
        var session = table.latestSession(HoldemSession.class).orElseThrow();
        if (project(player, table, session).filter(v -> accepts(v, request)).isEmpty()) return;
        switch (request.kind()) {
            case BET -> session.submit(player.getUUID(), request.token(), request.action(), request.target());
            case RESUME -> session.resume(player.getUUID());
            case CLEAR -> HoldemPanels.confirm(player, session);
            case CONFIRM_CLEAR -> {
                HoldemPanels.forget(player);
                table.clearMatch();
            }
            case CLOSE -> HoldemPanels.close(player, session);
        }
    }
}
