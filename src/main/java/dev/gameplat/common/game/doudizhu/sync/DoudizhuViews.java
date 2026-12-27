package dev.gameplat.common.game.doudizhu.sync;

import dev.gameplat.common.game.doudizhu.network.DoudizhuBoard;
import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.games.doudizhu.round.Settlement;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;

/** 只从授权席位提取手牌。接替确认只提供公开桌面和当下可用的管理动作。 */
public final class DoudizhuViews {
    private DoudizhuViews() {}

    public static DoudizhuBoard board(ResourceLocation dimension, BlockPos center, DoudizhuSession session) {
        var round = session.round();
        var bids = new HashMap<Integer, String>();
        for (var bid : round.bids()) bids.put(bid.seat(), bid.action().name());
        var moves = round.moves();
        var chosen = round.chosenSeats();
        var seats = new ArrayList<DoudizhuBoard.Seat>();
        for (int id : session.seatChairs().keySet().stream().sorted().toList()) {
            var operator = session.operator(id);
            var move = moves.get(id);
            var doubled = round.doubles().get(id);
            seats.add(new DoudizhuBoard.Seat(id, session.seatChairs().get(id),
                    operator.map(session::playerName).orElse(""), round.handSize(id),
                    !round.actions(id).isEmpty(), chosen.contains(id), doubled == null ? -1 : doubled ? 2 : 1,
                    bids.getOrDefault(id, ""), move == null ? List.of() : move.cards(),
                    move != null && move.cards().isEmpty(),
                    operator.isEmpty() ? "VACANT" : session.presence(id).orElseThrow().name(),
                    session.isManaged(id) ? operator : Optional.empty(), session.computers().maids().containsKey(id)));
        }
        // 只显示决策倒计时，不下发无解原因或自动过牌的内部阶段。
        var phase = round.publicPhase();
        int seconds = phase.isDecision() ? (int) ((round.publicRemainingMillis() + 999) / 1000) : 0;
        // 末手动画已公开春天，公共倍数随之翻倍。个人结果仍等展示结束后下发。
        int multiplier = round.settlement().map(Settlement::commonMultiplier)
                .orElse(round.bidMultiplier() << round.bombs());
        return new DoudizhuBoard(dimension, center, session.tableId(), session.roundId(), phase.name(),
                session.paused(), seconds, round.landlord().orElse(-1), round.candidate().orElse(-1),
                multiplier, round.bombs(), round.bottom(), round.targetCards(), List.copyOf(seats));
    }

    public static Optional<DoudizhuView> project(DoudizhuSession session, DoudizhuBoard board,
            UUID actor, boolean mounted, boolean op, BiPredicate<UUID, UUID> team,
            BiPredicate<UUID, UUID> offlineTeam) {
        if (!session.roundId().equals(board.roundId()) || !session.tableId().equals(board.tableId())) {
            return Optional.empty();
        }
        int self = session.seatOf(actor).orElse(-1);
        boolean seated = mounted && self >= 0 && session.presence(self).orElse(null) == Presence.SEATED
                && session.controls().allowsPlayer(self, actor);
        if (mounted && !seated) return Optional.empty();
        var round = session.round();
        boolean mutable = round.settlement().isEmpty();
        // 按真人绑定查队伍。断线托管仍有原玩家，女仆及电脑的参赛 UUID 不参与授权。
        boolean clear = mutable && (seated || op || session.seatChairs().keySet().stream()
                .filter(id -> !session.computers().isComputer(id))
                .anyMatch(id -> session.operator(id).filter(p -> team.test(actor, p)).isPresent()));
        var replacements = new ArrayList<Integer>();
        if (!seated) {
            if (self >= 0 || !mutable) return Optional.empty();
            for (var seat : board.seats()) {
                if (session.computers().isComputer(seat.id())) continue;
                if (session.canTakeOver(seat.id(), actor, session.operator(seat.id())
                        .filter(holder -> offlineTeam.test(actor, holder)).isPresent())) replacements.add(seat.id());
            }
            if (replacements.isEmpty() && !clear) return Optional.empty();
        }
        return Optional.of(new DoudizhuView(board, self, seated ? round.hand(self) : List.of(),
                seated && !session.paused() ? round.actions(self) : Set.of(),
                seated ? round.window() : 0L, session.manageRevision(), seated && session.paused(),
                seated && mutable, clear, List.copyOf(replacements),
                seated && session.isSettled() ? round.settlement().map(DoudizhuView.Result::from) : Optional.empty(),
                seated && session.needsMaidReplacement(), seated ? session.computers().maids() : Map.of()));
    }
}
