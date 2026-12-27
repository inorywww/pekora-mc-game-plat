package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.RoundState.PendingEffect;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.rules.DrawPenalty;
import dev.gameplat.engine.games.colorcards.rules.SinglePlay;
import dev.gameplat.engine.games.colorcards.rules.TableColors;
import dev.gameplat.engine.games.colorcards.save.ColorCardsSave;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

/** 快照转换只使用稳定的牌 ID。先校验旧窗口，再按当前规则迁移。 */
final class RoundPersistence {
    private RoundPersistence() {}

    record Loaded(RoundSeats seats, RoundState state) {}

    static Loaded restore(ColorCardsSave save, LongSupplier clockMillis, Set<Integer> computers)
            throws SnapshotException {
        if (save == null) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Snapshot is null");
        }
        StandardDeck deck = ColorCardsSave.deckForVersion(save.formatVersion());
        if (save.roundId() == null) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Missing roundId");
        }

        Map<String, Card> index = new HashMap<>();
        for (Card card : deck.contents()) index.put(card.id(), card);

        List<Integer> clockwise = new ArrayList<>(save.seats().size());
        Map<Integer, UUID> operators = new HashMap<>();
        Map<Integer, List<Card>> hands = new HashMap<>();
        for (var seatState : save.seats()) {
            if (seatState == null) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Null seat state");
            }
            clockwise.add(seatState.seat());
            operators.put(seatState.seat(), seatState.operator().orElse(null));
            List<Card> hand = new ArrayList<>(seatState.hand().size());
            for (String cardId : seatState.hand()) hand.add(resolveCard(index, cardId));
            hands.put(seatState.seat(), hand);
        }
        RoundSeats seats = RoundSeats.restore(clockwise, operators, save.seatHistory(), computers);
        RoundRandom random = RoundRandom.restored(seats.clockwise(),
                save.shuffleSeed(), save.lightningSeed(), save.colorChoiceSeed(), save.wheelSeed(), deck);

        List<Card> stock = new ArrayList<>(save.stock().size());
        for (String cardId : save.stock()) stock.add(resolveCard(index, cardId));
        List<Card> discards = new ArrayList<>(save.discards().size());
        for (String cardId : save.discards()) discards.add(resolveCard(index, cardId));
        Card top = resolveCard(index, save.topCard());
        Card lightningCard = null;
        if (save.lightningCard().isPresent()) {
            lightningCard = resolveCard(index, save.lightningCard().get());
            if (lightningCard.kind() != CardKind.LIGHTNING) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                        "Lightning slot holds non-lightning card: " + lightningCard.id());
            }
        }
        CardZones zones = CardZones.restore(deck, random, hands, stock, discards, top, lightningCard);

        TableColors colors;
        DrawPenalty penalty;
        try {
            colors = new TableColors(save.currentColor(), save.lightningColor());
            penalty = new DrawPenalty(save.penaltyAmount());
        } catch (RuntimeException ex) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, ex.getMessage());
        }

        TurnOrder turns = TurnOrder.restore(seats, save.turnNumber(), save.actingSeat(),
                save.turnSkipped(), save.clockwise(), save.bonus());
        Lightning lightning = Lightning.restore(zones, random, save.lightningPower(), save.lightningHit());

        PendingEffect pending = null;
        if (save.pendingWild().isPresent()) {
            var pw = save.pendingWild().get();
            Card card = resolveCard(index, pw.cardId());
            if ((card.kind() != CardKind.WILD && card.kind() != CardKind.WILD_DRAW_FOUR)
                    || pw.seat() != save.actingSeat() || !card.equals(top)) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                        "Inconsistent pending wild effect: " + pw);
            }
            pending = new PendingEffect(pw.seat(), card);
        }

        boolean hasDrawnChoice = save.drawnChoice().isPresent();
        if (hasDrawnChoice) {
            Card drawn = resolveCard(index, save.drawnChoice().get());
            // 旧版只有刚摸到的牌可以单出时才会开启 KEEP。
            if (!zones.hand(save.actingSeat()).contains(drawn)
                    || !SinglePlay.matches(top, colors, drawn, zones.lightning().isPresent())) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                        "Invalid drawn choice card: " + drawn.id());
            }
        }

        boolean stalemate = save.stalemate();
        OptionalInt winner = save.winner();
        if (stalemate && winner.isPresent()) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Cannot be both stalemate and winner");
        }
        if (winner.isPresent()) {
            int winSeat = winner.getAsInt();
            if (!seats.contains(winSeat) || zones.handSize(winSeat) != 0) {
                throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Invalid winner seat: " + winSeat);
            }
        }
        boolean settled = stalemate || winner.isPresent();
        if (settled && (hasDrawnChoice || pending != null)) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Settled round cannot carry pending wild or drawn choice");
        }
        if (!settled && save.openDecision().isPresent() && save.openDecision().get().seat() != save.actingSeat()) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Open decision seat does not match acting seat");
        }
        RoundDecisions decisions = RoundDecisions.restore(save.roundId(), seats, zones, clockMillis,
                save.decisionSequence(), save.openDecision(), settled);

        RoundState state = new RoundState(random, turns, zones, decisions, lightning, colors,
                pending, penalty, stalemate, winner);
        state.wheel = save.pendingWheel().orElse(null);
        WheelSnapshotValidation.validate(state, save);
        if (!settled) {
            DecisionTimeout openKind = decisions.currentTimeout().orElseThrow(() ->
                    new SnapshotException(SnapshotException.Reason.CORRUPTED, "Active round missing decision timeout"));
            validateOpenState(state, openKind, hasDrawnChoice);
            migrateLegacyDecision(state, openKind);
        }
        return new Loaded(seats, state);
    }

    private static void validateOpenState(RoundState state, DecisionTimeout openKind, boolean hasDrawnChoice)
            throws SnapshotException {
        if (hasDrawnChoice != (openKind == DecisionTimeout.KEEP)) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Inconsistent drawnChoice with timeout kind: " + openKind.key);
        }
        var options = state.responseOptions();
        PenaltyResponse expectedResponse = options.source();
        // 恢复和正常开窗共用反制候选规则，避免有牌可防时误用无反制短时限。
        if (expectedResponse != PenaltyResponse.NONE && openKind != DecisionTimeout.AFTER_EFFECT
                && openKind != DecisionTimeout.forResponse(options)) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Penalty window conflicts with available defenses");
        }
        boolean valid = switch (openKind) {
            case WHEEL_SPIN, WHEEL_BRAKE, WHEEL_DEAL, WHEEL_PASS, WHEEL_SODA -> state.wheel != null;
            case ADVANCE -> state.pending() == null && expectedResponse == PenaltyResponse.NONE;
            case AFTER_EFFECT -> state.pending() == null && !state.turns.bonus()
                    && (!state.turns.current().skipped() || state.lightning.hit())
                    && (state.decisions.blocked() == 0 || state.lightning.power() > 0);
            case RESUME_TURN -> !state.turns.bonus() && state.pending() == null && expectedResponse == PenaltyResponse.NONE
                    && !state.turns.current().skipped() && state.hasPlay(state.turns.current().seat());
            case BLOCKED -> !state.turns.bonus() && state.pending() == null && expectedResponse == PenaltyResponse.NONE
                    && !state.turns.current().skipped() && !state.zones.canDraw()
                    && !state.hasPlay(state.turns.current().seat());
            case PREPARING -> state.turns.current().number() == 1 && state.turns.clockwise() && !state.turns.bonus()
                    && !state.turns.current().skipped() && state.pending() == null && !state.penalty().active()
                    && state.lightning.power() == 0 && state.top().color() != CardColor.NONE
                    && state.colors().equals(TableColors.opening(state.top())) && state.zones.discardPileSize() == 1
                    && state.random.seats().stream().allMatch(seat -> state.zones.handSize(seat) == RoundOpening.HAND_SIZE);
            case KEEP, NORMAL -> state.pending() == null && !state.turns.bonus() && !state.turns.current().skipped()
                    && expectedResponse == PenaltyResponse.NONE;
            case AUTO_SKIP -> state.pending() == null && state.turns.current().skipped()
                    && !state.turns.bonus() && expectedResponse == PenaltyResponse.NONE
                    && state.top().kind() == CardKind.SKIP;
            case AUTO_NORMAL -> state.pending() == null && !state.turns.bonus() && !state.turns.current().skipped()
                    && expectedResponse == PenaltyResponse.NONE && !state.hasPlay(state.turns.current().seat())
                    && (state.decisions.blocked() == 0 || !state.zones.canDraw());
            case AUTO_BONUS -> state.pending() == null && state.turns.bonus() && !state.turns.current().skipped()
                    && expectedResponse == PenaltyResponse.NONE && !state.hasPlay(state.turns.current().seat());
            case BONUS -> state.pending() == null && state.turns.bonus() && !state.turns.current().skipped()
                    && expectedResponse == PenaltyResponse.NONE;
            case COLOR -> state.pending() != null && !state.turns.current().skipped() && !state.lightning.hit();
            case ORDINARY, AUTO_ORDINARY, UNDEFENDED_ORDINARY -> state.pending() == null && !state.turns.bonus()
                    && !state.turns.current().skipped() && expectedResponse == PenaltyResponse.ORDINARY;
            case LIGHTNING, AUTO_LIGHTNING, UNDEFENDED_LIGHTNING -> state.pending() == null && !state.turns.bonus()
                    && expectedResponse == PenaltyResponse.LIGHTNING;
        };
        if (!valid) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED,
                    "Open decision " + openKind.key + " conflicts with round state");
        }
    }

    private static void migrateLegacyDecision(RoundState state, DecisionTimeout openKind) {
        if (openKind == DecisionTimeout.KEEP) {
            // 旧版摸后选择已将牌放入手牌，直接保留并推进一次，不重复摸牌。
            state.decisions.clearForMigration();
            new TurnProgression(state).advance(false);
        } else if ((openKind == DecisionTimeout.NORMAL || openKind == DecisionTimeout.BONUS)
                && !state.hasPlay(state.turns.current().seat())) {
            state.decisions.migrateUnplayable();
        }
    }

    private static Card resolveCard(Map<String, Card> index, String id) throws SnapshotException {
        if (id == null) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Null card ID");
        }
        Card card = index.get(id);
        if (card == null) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Unknown card ID: " + id);
        }
        return card;
    }

    static ColorCardsSave exportSave(RoundState state, UUID roundId, RoundSeats seats) {
        List<ColorCardsSave.SeatState> seatStates = seats.clockwise().stream()
                .map(seat -> new ColorCardsSave.SeatState(seat, Optional.ofNullable(seats.player(seat)),
                        state.zones.hand(seat).stream().map(Card::id).toList()))
                .toList();
        return new ColorCardsSave(
                ColorCardsSave.versionForDeck(state.zones.deck),
                roundId,
                seatStates,
                seats.boundHistory(),
                state.zones.stock().stream().map(Card::id).toList(),
                state.zones.discards().stream().map(Card::id).toList(),
                state.top().id(),
                state.zones.lightning().map(Card::id),
                state.colors().current(),
                state.colors().lightning(),
                state.turns.current().number(),
                state.turns.current().seat(),
                state.turns.current().skipped(),
                state.turns.clockwise(),
                state.turns.bonus(),
                state.penalty().amount(),
                state.lightning.power(),
                state.lightning.hit(),
                state.pending() == null ? Optional.empty()
                        : Optional.of(new ColorCardsSave.PendingWild(state.pending().seat(), state.pending().card().id())),
                Optional.empty(),
                state.decisions.sequence(),
                state.decisions.exportOpenDecision(),
                state.random.shuffleSeed(),
                state.random.lightningSeed(),
                state.random.colorChoiceSeed(),
                state.stalemate(),
                state.winner(),
                state.random.wheelSeed(),
                Optional.ofNullable(state.wheel)
        );
    }
}
