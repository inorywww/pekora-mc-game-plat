package dev.gameplat.engine.games.doudizhu.ai;

import dev.gameplat.engine.games.doudizhu.cards.Rank;
import dev.gameplat.engine.games.doudizhu.rules.PlayPattern;

import static dev.gameplat.engine.games.doudizhu.cards.Rank.*;
import static dev.gameplat.engine.games.doudizhu.rules.PlayKind.*;

/** 仅按公开余牌数和已知牌面估计风险。未知牌不划给特定座位，也不从过牌用时猜牌。 */
final class PlayPosition {
    private final int[] unseen = new int[Rank.values().length];
    private final int[] known = new int[unseen.length];
    private final int knownCount;
    private final int firstEnemy;
    private final int secondEnemy;
    private final int partner;
    private final int next;
    private final DoudizhuInput input;

    PlayPosition(DoudizhuInput input) {
        this.input = input;
        var order = input.counterclockwise();
        int self = order.indexOf(input.seat());
        next = order.get((self + 1) % order.size());
        int other = order.get((self + 2) % order.size());
        int landlord = input.landlord().orElseThrow();
        partner = landlord == input.seat() ? -1 : next == landlord ? other : next;
        firstEnemy = input.handSizes().get(partner == -1 ? next : landlord);
        secondEnemy = partner == -1 ? input.handSizes().get(other) : 0;

        for (var rank : Rank.values()) unseen[rank.ordinal()] = rank.isJoker() ? 1 : 4;
        for (var card : input.played()) unseen[card.rank().ordinal()]--;
        for (var card : input.hand()) unseen[card.rank().ordinal()]--;
        // 地主还没打出的明底占用其手牌名额。按实体牌扣除，避免误消去同点不同花色的牌。
        int outstanding = 0;
        if (partner != -1) {
            for (var card : input.bottom()) {
                if (input.played().contains(card)) continue;
                known[card.rank().ordinal()]++;
                outstanding++;
            }
        }
        knownCount = outstanding;
    }

    boolean urgent() {
        return firstEnemy <= 2 || secondEnemy > 0 && secondEnemy <= 2;
    }

    boolean partnerLeads() {
        return partner != -1 && input.leader().orElseThrow() == partner;
    }

    boolean partnerIsSafe(PlayPattern target) {
        // 地主已经让过时，过牌即可把牌权交给队友。
        return next == partner || !threatensFinish(target);
    }

    boolean feedsPartner(PlayPattern play) {
        if (partner != next || input.target().isPresent()) return false;
        int count = input.handSizes().get(partner);
        return (count == 1 && play.kind() == SINGLE || count == 2 && play.kind() == PAIR)
                && !threatensFinish(play);
    }

    boolean threatensFinish(PlayPattern play) {
        // 地主余四张且三张同点明底尚未打出，此时要防第四张。不能仅凭余四张就假定有炸弹。
        if (firstEnemy == 4 && knownCount == 3 && play.kind() != ROCKET) {
            int low = play.isBomb() ? play.high().ordinal() + 1 : 0;
            for (int rank = low; rank <= TWO.ordinal(); rank++) {
                if (known[rank] == 3 && unseen[rank] == 4) return true;
            }
        }
        return (firstEnemy == play.cardCount() || secondEnemy == play.cardCount()) && largerBodyPossible(play);
    }

    boolean canBeBeaten(PlayPattern play) {
        if (play.kind() == ROCKET) return false;
        int room = Math.max(firstEnemy, secondEnemy) - knownCount;
        int small = SMALL_JOKER.ordinal(), big = BIG_JOKER.ordinal();
        if (unseen[small] > 0 && unseen[big] > 0 && room >= 2 - known[small] - known[big]) return true;
        int lowestBomb = play.isBomb() ? play.high().ordinal() + 1 : 0;
        for (int rank = lowestBomb; rank <= TWO.ordinal(); rank++) {
            if (unseen[rank] == 4 && room >= 4 - known[rank]) return true;
        }
        return largerBodyPossible(play);
    }

    /** 只做上界判断。若连更大的主体都凑不出，带牌再好也压不住。 */
    private boolean largerBodyPossible(PlayPattern play) {
        int max = Math.max(firstEnemy, secondEnemy);
        if (play.isBomb() || max < play.cardCount()) return false;
        int copies = switch (play.kind()) {
            case SINGLE, STRAIGHT -> 1;
            case PAIR, PAIR_STRAIGHT -> 2;
            case FOUR_PAIRS, FOUR_SINGLES -> 4;
            default -> 3;
        };
        int limit = play.kind() == SINGLE ? BIG_JOKER.ordinal() : play.groups() == 1 ? TWO.ordinal() : ACE.ordinal();
        for (int high = play.high().ordinal() + 1; high <= limit; high++) {
            int free = max - knownCount;
            for (int rank = high; rank > high - play.groups(); rank--) {
                if (unseen[rank] < copies) {
                    free = -1;
                    break;
                }
                free -= Math.max(0, copies - known[rank]);
            }
            if (free >= 0) return true;
        }
        return false;
    }
}
