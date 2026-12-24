package dev.gameplat.engine.games.colorcards;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.save.SnapshotException;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/** 只负责实体牌的归属，出牌合法性和效果顺序由对局决定。 */
final class CardZones {
    final StandardDeck deck;
    private final RoundRandom random;
    private final Map<Integer, List<Card>> hands = new HashMap<>();
    private final ArrayDeque<Card> stock;
    private final List<Card> discards = new ArrayList<>();
    private final Set<Card> resolving = new HashSet<>();
    // 顶牌和场上闪电单独持有，回收时无需从弃牌中再筛除。
    private Card top;
    private Card lightning;

    CardZones(RoundRandom random) {
        deck = StandardDeck.CURRENT;
        this.random = random;
        stock = new ArrayDeque<>(random.initialDeck());
        for (int seat : random.seats()) {
            hands.put(seat, new ArrayList<>());
        }
    }

    private CardZones(StandardDeck deck, RoundRandom random, Map<Integer, List<Card>> hands, List<Card> stock,
                      List<Card> discards, Card top, Card lightning) {
        this.random = random;
        this.deck = deck;
        this.stock = new ArrayDeque<>(stock);
        this.discards.addAll(discards);
        this.top = top;
        this.lightning = lightning;
        for (int seat : random.seats()) {
            this.hands.put(seat, new ArrayList<>(hands.getOrDefault(seat, List.of())));
        }
    }

    static CardZones restore(StandardDeck deck, RoundRandom random, Map<Integer, List<Card>> hands, List<Card> stock,
                             List<Card> discards, Card top, Card lightning) throws SnapshotException {
        if (top == null) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, "Missing top card");
        }
        CardZones zones = new CardZones(deck, random, hands, stock, discards, top, lightning);
        try {
            zones.verifyOwnership();
        } catch (IllegalStateException ex) {
            throw new SnapshotException(SnapshotException.Reason.CORRUPTED, ex.getMessage());
        }
        return zones;
    }

    List<Card> stock() {
        return List.copyOf(stock);
    }

    List<Card> discards() {
        return List.copyOf(discards);
    }

    boolean hasSeats(List<Integer> seats) {
        return hands.keySet().equals(Set.copyOf(seats));
    }

    int handSize(int seat) {
        return requireHand(seat).size();
    }

    int discardPileSize() {
        // 顶牌独立保存，场上正在传递的闪电不属于弃牌堆。
        return discards.size() + (top == null ? 0 : 1);
    }

    int stockSize() {
        return stock.size();
    }

    List<Card> hand(int seat) {
        return List.copyOf(requireHand(seat));
    }

    private List<Card> requireHand(int seat) {
        List<Card> hand = hands.get(seat);
        if (hand == null) {
            throw new IllegalArgumentException("Unknown seat: " + seat);
        }
        return hand;
    }

    Card revealOpening() {
        if (top != null || stock.isEmpty()) {
            throw new IllegalStateException("Cannot reveal opening card");
        }
        // 首牌仍在牌堆中时整堆洗回，不能把无色牌移入弃牌或挪到堆底。
        while (stock.getFirst().color() == CardColor.NONE) {
            if (stock.stream().noneMatch(card -> card.color() != CardColor.NONE)) {
                throw new IllegalStateException("No colored card left");
            }
            List<Card> shuffled = random.reshuffle(List.copyOf(stock));
            stock.clear();
            stock.addAll(shuffled);
        }
        top = stock.removeFirst();
        return top;
    }

    Optional<Card> top() {
        return Optional.ofNullable(top);
    }

    Optional<Card> lightning() {
        return Optional.ofNullable(lightning);
    }

    boolean canDraw() {
        return !stock.isEmpty() || !discards.isEmpty();
    }

    List<Card> draw(int seat, int count) {
        return draw(seat, count, ignored -> {});
    }

    List<Card> draw(int seat, int count, Consumer<PublicAction.Event> emit) {
        if (count < 0) {
            throw new IllegalArgumentException("Negative draw count");
        }
        List<Card> hand = requireHand(seat);
        List<Card> drawn = new ArrayList<>();
        // 一次摸牌跨越回收点时先发完原牌堆，剩余不足则只返回实际摸到的牌。
        while (drawn.size() < count && canDraw()) {
            if (stock.isEmpty()) {
                stock.addAll(random.reshuffle(discards));
                discards.clear();
                emit.accept(new PublicAction.Recycled(stock.size()));
            }
            // 每段只从当前牌堆取，恰好摸完时不提前触发下一次洗牌。
            int batch = Math.min(count - drawn.size(), stock.size());
            for (int i = 0; i < batch; i++) drawn.add(stock.removeFirst());
            emit.accept(new PublicAction.Drew(seat, batch));
        }
        hand.addAll(drawn);
        return List.copyOf(drawn);
    }

    void beginPlay(int seat, List<Card> cards) {
        List<Card> hand = requireHand(seat);
        // 整组校验后才移牌，避免同一张实体牌重复提交或部分扣牌。
        if (cards.isEmpty() || new HashSet<>(cards).size() != cards.size() || !hand.containsAll(cards)) {
            throw new IllegalArgumentException("Invalid cards for seat " + seat);
        }
        hand.removeAll(cards);
        resolving.addAll(cards);
    }

    // 清空产生的数字牌直接进入可回收区，不能覆盖清空牌本身。
    void discardNumbers(int seat, CardColor color) {
        List<Card> hand = requireHand(seat);
        List<Card> removed = hand.stream()
                .filter(card -> card.kind() == CardKind.NUMBER && card.color() == color).toList();
        hand.removeAll(removed);
        discards.addAll(removed);
    }

    void settleOnTop(Card card) {
        takeResolving(card);
        if (top != null) {
            discards.add(top);
        }
        top = card;
    }

    void discard(Card card) {
        takeResolving(card);
        discards.add(card);
    }

    void placeLightning(Card card) {
        if (lightning != null || card.kind() != CardKind.LIGHTNING) {
            throw new IllegalStateException("Cannot place lightning");
        }
        takeResolving(card);
        lightning = card;
    }

    void expireLightning() {
        if (lightning == null) {
            throw new IllegalStateException("No active lightning");
        }
        discards.add(lightning);
        lightning = null;
    }

    private void takeResolving(Card card) {
        if (!resolving.remove(card)) {
            throw new IllegalStateException("Card is not resolving: " + card);
        }
    }

    // 测试时按实体 ID 检查所有区域，不能只核对总数。
    void verifyOwnership() {
        List<Card> all = new ArrayList<>(stock);
        hands.values().forEach(all::addAll);
        all.addAll(discards);
        all.addAll(resolving);
        if (top != null) all.add(top);
        if (lightning != null) all.add(lightning);

        Set<String> missing = new HashSet<>();
        deck.contents().forEach(card -> missing.add(card.id()));
        for (Card card : all) {
            if (!missing.remove(card.id())) {
                throw new IllegalStateException("Duplicate or unknown card: " + card.id());
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Missing cards: " + missing);
        }
    }
}
