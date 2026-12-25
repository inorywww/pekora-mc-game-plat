package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.Rank;
import dev.gameplat.engine.games.doudizhu.rules.PlayKind;
import dev.gameplat.engine.games.doudizhu.rules.PlayPattern;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 轮次按最后一次成功出牌的席位闭合，过牌不改变目标，也不永久排除该席。 */
final class PlayState {
    private final DoudizhuSeats seats;
    private final Map<Integer, Integer> playCounts = new HashMap<>();
    private final Map<Integer, DoudizhuRound.Move> moves = new HashMap<>();
    private int actor;
    private int leader;
    private int bombs;
    private boolean rocketPlayed;
    private PlayPattern target;
    private DoudizhuRound.Move lastMove;
    private List<PokerCard> targetCards = List.of();

    PlayState(DoudizhuSeats seats, int landlord) {
        this.seats = seats;
        for (int seat : seats.counterclockwise()) playCounts.put(seat, 0);
        actor = leader = landlord;
    }

    PlayState(DoudizhuSeats seats, RoundSnapshot.Turn saved) {
        this.seats = seats;
        actor = saved.actor();
        leader = saved.leader();
        bombs = saved.bombs();
        rocketPlayed = saved.rocketPlayed();
        playCounts.putAll(saved.playCounts());
        targetCards = saved.targetCards();
        target = targetCards.isEmpty() ? null : PlayRules.classify(targetCards).orElseThrow();
        moves.putAll(saved.moves());
        lastMove = saved.lastMove().orElse(null);
    }

    RoundSnapshot.Turn snapshot() {
        return new RoundSnapshot.Turn(actor, leader, bombs, rocketPlayed, playCounts, targetCards, moves, lastMove());
    }

    int actor() { return actor; }
    int bombs() { return bombs; }
    boolean rocketPlayed() { return rocketPlayed; }
    int leader() { return leader; }
    Map<Integer, Integer> playCounts() { return Map.copyOf(playCounts); }
    Optional<PlayPattern> target() { return Optional.ofNullable(target); }
    List<PokerCard> targetCards() { return targetCards; }
    Optional<DoudizhuRound.Move> lastMove() { return Optional.ofNullable(lastMove); }
    Map<Integer, DoudizhuRound.Move> moves() { return Map.copyOf(moves); }
    void clearMoves() { moves.clear(); }

    void played(List<PokerCard> selected, PlayPattern pattern, boolean finished) {
        lastMove = new DoudizhuRound.Move(actor, selected);
        moves.put(actor, lastMove);
        playCounts.merge(actor, 1, Integer::sum);
        if (pattern.isBomb()) bombs++;
        if (pattern.kind() == PlayKind.ROCKET) rocketPlayed = true;
        leader = actor;
        if (finished || pattern.kind() == PlayKind.ROCKET) {
            clearTarget();
        } else {
            target = pattern;
            targetCards = lastMove.cards();
            actor = seats.next(actor);
        }
    }

    void pass() {
        lastMove = new DoudizhuRound.Move(actor, List.of());
        moves.put(actor, lastMove);
        actor = seats.next(actor);
        if (actor == leader) clearTarget();
    }

    private void clearTarget() {
        target = null;
        targetCards = List.of();
    }

    boolean mustPass(RoundCards cards) {
        return target != null && !PlayRules.canFollow(cards.hand(actor), target);
    }

    static List<PokerCard> timeoutLead(List<PokerCard> hand) {
        if (PlayRules.classify(hand).isPresent()) return hand;
        var counts = new EnumMap<Rank, Integer>(Rank.class);
        for (var card : hand) counts.merge(card.rank(), 1, Integer::sum);
        boolean rocket = counts.containsKey(Rank.SMALL_JOKER) && counts.containsKey(Rank.BIG_JOKER);
        // 同一优先级只看点数。两张王同时在手时不能把任意一张视为独立单牌。
        PokerCard best = null;
        int bestCost = Integer.MAX_VALUE;
        for (var card : hand) {
            int cost = switch (counts.get(card.rank())) {
                case 1 -> rocket && card.rank().isJoker() ? 2 : 0;
                case 2, 3 -> 1;
                default -> 2;
            };
            if (cost < bestCost || (cost == bestCost && card.rank().compareTo(best.rank()) < 0)) {
                best = card;
                bestCost = cost;
            }
        }
        return List.of(best);
    }
}
