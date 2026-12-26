package dev.gameplat.engine.games.doudizhu.round;

import dev.gameplat.engine.games.doudizhu.DoudizhuSeats;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.PokerDeal;
import dev.gameplat.engine.games.doudizhu.rules.PlayKind;
import dev.gameplat.engine.games.doudizhu.rules.PlayPattern;
import dev.gameplat.engine.games.doudizhu.rules.PlayRules;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

/** 恢复时交叉检查各牌区、行动席及阶段。存档中不保存可由当前状态推导出的结算和合法动作。 */
final class RoundValidation {
    private RoundValidation() {}

    static Bidding bidding(DoudizhuSeats seats, RoundSnapshot saved) {
        var order = seats.counterclockwise();
        require(order.contains(saved.openingSeat()) && order.contains(saved.forcedSeat()), "opening seats");
        require(saved.dealNumber() == 1 || saved.dealNumber() == 2, "deal number");
        int first = saved.dealNumber() == 1 ? saved.openingSeat() : seats.next(saved.openingSeat());
        var bidding = new Bidding(seats, first);
        // 至多四条公开叫抢声明已唯一确定资格、候选人和倍数，不独立信任一份冗余状态。
        for (var bid : saved.bids()) {
            require(!bidding.finished() && bid.seat() == bidding.actor(), "bid order");
            require(bidding.firstCaller().isPresent()
                    ? bid.action() == Action.ROB || bid.action() == Action.DECLINE_ROB
                    : bid.action() == Action.CALL || bid.action() == Action.DECLINE_CALL, "bid action");
            bidding.accept(bid.action());
        }
        boolean redeal = bidding.finished() && bidding.candidate().isEmpty() && saved.dealNumber() == 1;
        require(switch (saved.phase()) {
            case DEAL -> saved.bids().isEmpty();
            case CALL -> !bidding.finished() && bidding.firstCaller().isEmpty();
            case ROB -> !bidding.finished() && bidding.firstCaller().isPresent();
            case SHOW_BID -> !saved.bids().isEmpty() && !redeal;
            case REDEAL -> redeal;
            default -> bidding.finished() && !redeal;
        }, "bid phase");
        return bidding;
    }

    static void check(DoudizhuSeats seats, RoundSnapshot saved, OptionalInt landlord, boolean forced) {
        boolean revealed = switch (saved.phase()) {
            case DEAL, CALL, ROB, SHOW_BID, REDEAL, LANDLORD -> false;
            default -> true;
        };
        require(saved.turn().isPresent() == revealed, "turn phase");
        var choices = saved.choices();
        require(seats.counterclockwise().containsAll(choices.keySet()), "unknown doubling seat");
        if (!revealed || saved.phase() == Phase.REVEAL || forced) require(choices.isEmpty(), "early double");
        if (saved.phase() == Phase.DOUBLE) require(!forced && choices.size() < 3, "double window");
        if (saved.phase() == Phase.SHOW_DOUBLES) require(!forced, "forced double");
        var cards = new ArrayList<>(saved.played());
        require(saved.bottom().size() == 3 && new HashSet<>(saved.bottom()).size() == 3, "bottom");
        require(saved.hands().keySet().equals(Set.copyOf(seats.counterclockwise())), "hand seats");
        for (var hand : saved.hands().values()) {
            require(hand.equals(hand.stream().sorted(PokerCard.HAND_ORDER).toList()), "unsorted hand");
            cards.addAll(hand);
        }
        if (!revealed) {
            require(saved.played().isEmpty()
                    && saved.hands().values().stream().allMatch(hand -> hand.size() == PokerDeal.HAND_SIZE),
                    "initial deal");
            cards.addAll(saved.bottom());
        } else {
            int owner = landlord.orElseThrow();
            var possibleBottom = new HashSet<>(saved.played());
            possibleBottom.addAll(saved.hands().get(owner));
            require(possibleBottom.containsAll(saved.bottom()), "bottom ownership");
            checkTurn(seats, saved, owner);
        }
        require(cards.size() == PokerCard.deck().size() && new HashSet<>(cards).size() == cards.size(),
                "card conservation");
        require(saved.phase() == Phase.SETTLED ? saved.remainingMillis() == 0
                : saved.remainingMillis() > 0 && saved.remainingMillis() <= limit(saved), "timer");
    }

    private static void checkTurn(DoudizhuSeats seats, RoundSnapshot saved, int landlord) {
        var turn = saved.turn().orElseThrow();
        var counts = turn.playCounts();
        require(counts.keySet().equals(saved.hands().keySet()) && counts.containsKey(turn.actor())
                && counts.containsKey(turn.leader()), "turn seats");
        boolean finished = saved.phase() == Phase.FINISH || saved.phase() == Phase.SETTLED;
        int totalPlays = 0;
        int rocket = turn.rocketPlayed() ? 1 : 0;
        int maxBombs = 0;
        for (int seat : counts.keySet()) {
            int left = saved.hands().get(seat).size();
            int played = (seat == landlord ? PokerDeal.MAX_HAND_SIZE : PokerDeal.HAND_SIZE) - left;
            int count = counts.get(seat);
            require(count >= 0 && count <= played && (count == 0) == (played == 0), "play count");
            require((left == 0) == (finished && turn.leader() == seat), "finisher");
            // 每手至少消耗一张，普通炸弹额外消耗三张，王炸只多一张。按席限制，
            // 避免坏档透支其余手牌的炸弹额度，直到末手才违反结算上限。
            maxBombs += Math.min(count, (played - count + 2 * rocket) / 3);
            totalPlays += count;
        }
        long possibleBombs = saved.played().stream().map(PokerCard::rank).distinct()
                .filter(rank -> saved.played().stream().filter(card -> card.rank() == rank).count() == 4).count();
        require(turn.bombs() >= rocket && turn.bombs() <= maxBombs && turn.bombs() <= possibleBombs + rocket,
                "bomb count");
        if (turn.rocketPlayed()) {
            require(saved.played().stream().filter(card -> card.rank().isJoker()).count() == 2, "rocket");
        }
        if (totalPlays == 0) {
            require(turn.actor() == landlord && turn.leader() == landlord && turn.lastMove().isEmpty()
                    && turn.targetCards().isEmpty() && turn.moves().isEmpty(), "first lead");
            require(switch (saved.phase()) {
                case REVEAL, DOUBLE, SHOW_DOUBLES, LEAD -> true;
                default -> false;
            }, "opening phase");
            return;
        }
        require(counts.get(landlord) > 0 && counts.get(turn.leader()) > 0, "leader");
        checkMoves(seats, saved, turn, landlord, finished);
    }

    private static void checkMoves(DoudizhuSeats seats, RoundSnapshot saved, RoundSnapshot.Turn turn,
                                   int landlord, boolean finished) {
        var last = turn.lastMove().orElseThrow();
        require(turn.playCounts().containsKey(last.seat()), "last seat");
        if (saved.phase() == Phase.LEAD) {
            require(turn.moves().isEmpty(), "stale table moves");
        } else {
            require(last.equals(turn.moves().get(last.seat())), "last move");
            checkVisible(seats.counterclockwise(), saved, turn, landlord, last.seat());
        }
        boolean pass = last.cards().isEmpty();
        boolean rocket = !pass && PlayRules.classify(last.cards()).orElseThrow().kind() == PlayKind.ROCKET;
        require(!rocket || turn.rocketPlayed(), "missing rocket");
        require(pass || last.seat() == turn.leader(), "last player");
        require(turn.actor() == (finished || rocket ? last.seat() : seats.next(last.seat())), "next actor");
        boolean hasTarget = !turn.targetCards().isEmpty();
        require(hasTarget == (turn.actor() != turn.leader()), "target actor");
        if (saved.phase() == Phase.LEAD && rocket) {
            checkSuffix(saved.played(), saved.played().size(), last.cards());
        }
        if (hasTarget) {
            var target = PlayRules.classify(turn.targetCards()).orElseThrow();
            var move = turn.moves().get(turn.leader());
            require(move != null && move.cards().equals(turn.targetCards()) && target.kind() != PlayKind.ROCKET,
                    "target cards");
            // 出牌展示先于跟牌窗口，两种手牌都可能停在此处。只在窗口中核对可选操作。
            if (saved.phase() == Phase.FOLLOW || saved.phase() == Phase.AUTO_PASS) {
                boolean canFollow = PlayRules.canFollow(saved.hands().get(turn.actor()), target);
                require(canFollow == (saved.phase() == Phase.FOLLOW), "response availability");
            }
        }
        require(switch (saved.phase()) {
            case LEAD -> !hasTarget && (pass || rocket);
            case FOLLOW, AUTO_PASS -> hasTarget;
            case PLAY_PAUSE -> hasTarget || pass || rocket;
            case FINISH, SETTLED -> !pass && !hasTarget;
            default -> false;
        }, "play phase");
    }

    // 各席最后一次动作对应本轮末尾至多三次连续行动。跳过过牌后，有效组合必须依次压过前手。
    private static void checkVisible(List<Integer> order, RoundSnapshot saved, RoundSnapshot.Turn turn,
                                     int landlord, int lastSeat) {
        int end = saved.played().size();
        int bombs = 0;
        PlayPattern newer = null;
        require(turn.moves().size() <= order.size(), "too many moves");
        for (int i = 0; i < turn.moves().size(); i++) {
            int seat = order.get(Math.floorMod(order.indexOf(lastSeat) - i, order.size()));
            var move = turn.moves().get(seat);
            require(move != null && move.seat() == seat, "move seat");
            var cards = move.cards();
            if (cards.isEmpty()) continue;
            int initial = seat == landlord ? PokerDeal.MAX_HAND_SIZE : PokerDeal.HAND_SIZE;
            int played = initial - saved.hands().get(seat).size();
            int count = turn.playCounts().get(seat);
            require(count > 0 && cards.size() + count - 1 <= played && (count > 1 || cards.size() == played),
                    "move size");
            require(seat == landlord || cards.stream().noneMatch(saved.bottom()::contains), "farmer used bottom");
            end = checkSuffix(saved.played(), end, cards);
            var pattern = PlayRules.classify(cards).orElseThrow(() -> new IllegalArgumentException("Invalid move"));
            require(newer == null ? seat == turn.leader() : newer.beats(pattern), "move comparison");
            if (pattern.kind() == PlayKind.BOMB) bombs++;
            if (turn.rocketPlayed() && pattern.kind() != PlayKind.ROCKET) {
                require(cards.stream().noneMatch(card -> card.rank().isJoker()), "split played rocket");
            }
            newer = pattern;
        }
        require(newer != null, "missing leading move");
        require(bombs + (turn.rocketPlayed() ? 1 : 0) <= turn.bombs(), "missing bomb");
    }

    private static int checkSuffix(List<PokerCard> played, int end, List<PokerCard> cards) {
        int start = end - cards.size();
        require(start >= 0 && played.subList(start, end).equals(cards), "recent play");
        return start;
    }

    private static long limit(RoundSnapshot saved) {
        return switch (saved.phase()) {
            case DEAL -> RoundTiming.DEAL_MS;
            case SHOW_DOUBLES -> RoundTiming.SHOW_DOUBLES_MS;
            case FINISH -> RoundTiming.FINISH_MS;
            case CALL, ROB, DOUBLE, LEAD, FOLLOW -> saved.phase().decisionSeconds(saved.played().isEmpty()) * 1_000L;
            case SHOW_BID -> RoundTiming.bidMillis(saved.bids().get(saved.bids().size() - 1).action());
            case REDEAL -> RoundTiming.REDEAL_MS;
            case REVEAL -> RoundTiming.REVEAL_MS;
            // 允许读入原来的 4 秒自动窗口。校验通过后再把余量限制到新时限。
            case AUTO_PASS -> 4_000;
            case LANDLORD -> RoundTiming.LANDLORD_MS;
            case PLAY_PAUSE -> {
                var last = saved.turn().orElseThrow().lastMove().orElseThrow();
                if (last.cards().isEmpty()) yield RoundTiming.PASS_MS;
                var kind = PlayRules.classify(last.cards()).orElseThrow().kind();
                // 旧局王炸展示为 2.5 秒。保留存档剩余时间，新局照常只开 2 秒。
                yield kind == PlayKind.ROCKET ? 2_500 : RoundTiming.playMillis(kind);
            }
            case SETTLED -> 0;
        };
    }

    private static void require(boolean valid, String detail) {
        if (!valid) throw new IllegalArgumentException("Invalid doudizhu " + detail);
    }
}
