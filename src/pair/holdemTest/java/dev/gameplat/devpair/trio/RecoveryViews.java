package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.texasholdem.network.HoldemReady;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.game.texasholdem.sync.HoldemSync;
import dev.gameplat.common.game.texasholdem.sync.RecoveryProjection;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemMatch;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static dev.gameplat.devpair.trio.HoldemChecks.check;

/** 双人恢复实测。通道各自采样，只交叉比对同局同手已确定的事实，不要求两包同时到。 */
final class RecoveryViews {
    static final boolean ENABLED = System.getProperty("pekora.trio.test", "").matches("g5cPair[0-9]{2,6}");
    private static final Logger LOG = LogUtils.getLogger();
    private static final Map<Hand, RecoveryViews> HANDS = new HashMap<>();
    private static final Map<Channel, String> LAST = new HashMap<>();
    private static final Map<UUID, Binding> BINDINGS = new HashMap<>();

    private record Hand(UUID round, int number) {}
    private record Channel(String side, String name) {}
    private record Binding(UUID table, Map<Integer, String> names, Map<Integer, Integer> chairs) {}

    private final Map<Integer, List<HoldemCard>> holes = new HashMap<>();
    private final Map<Integer, Integer> opening = new HashMap<>(), closing = new HashMap<>();
    private final Map<Long, String> events = new HashMap<>();
    private final Map<Channel, Long> through = new HashMap<>();
    private final Set<String> verified = new HashSet<>();
    private List<HoldemCard> board = List.of();
    private HandResult result;
    private int dealer = -1;

    static void server(String side, ServerPlayer player, TableBlockEntity table, HoldemSession session) {
        if (session == null) {
            sample(side, null, null);
            return;
        }
        var dimension = Objects.requireNonNull(table.getLevel()).dimension().location();
        sample(side, RecoveryProjection.seated(player, table, session),
                HoldemSync.board(dimension, table.getBlockPos(), session));
    }

    static void sample(String side, HoldemState personal, HoldemState board) {
        observe(new Channel(side, "personal"), personal);
        observe(new Channel(side, "board"), board);
    }

    private static void observe(Channel channel, HoldemState s) {
        if (s == null) {
            if (LAST.remove(channel) != null) LOG.info("[G5C] CLEAR side={} channel={}", channel.side, channel.name);
            return;
        }
        var v = s.view();
        var key = new Hand(s.roundId(), v.handNumber());
        var hand = HANDS.computeIfAbsent(key, ignored -> new RecoveryViews());
        String tag = "side=" + channel.side + " channel=" + channel.name + " round=" + key.round + " hand=" + key.number;
        hand.table(key, s, tag);
        if (channel.name.equals("personal")) hand.personal(channel.side, s, tag);
        else checkBoard(s, tag);
        hand.log(channel, s, tag);
    }

    private void table(Hand key, HoldemState s, String tag) {
        var v = s.view();
        var chairs = v.seats().stream().collect(Collectors.toMap(HoldemView.Seat::seatId, HoldemView.Seat::chairIndex));
        check(v.handLimit() == 4 && Set.copyOf(s.names().values()).equals(Set.of("TableA", "TableB"))
                && chairs.size() == 2 && s.drivers().computers().isEmpty() && s.drivers().maids().isEmpty(), tag + " seats");
        stable(BINDINGS, key.round, new Binding(s.tableId(), s.names(), chairs), tag + " binding");
        var previous = HANDS.get(new Hand(key.round, key.number - 1));
        check(v.dealer() == v.smallBlind() && v.dealer() != v.bigBlind() && chairs.containsKey(v.bigBlind())
                && chairs.containsKey(v.dealer()) && (dealer < 0 || dealer == v.dealer())
                && (previous == null || previous.dealer != v.dealer()), tag + " blinds");
        dealer = v.dealer();
        var common = Math.min(board.size(), v.board().size());
        check(board.subList(0, common).equals(v.board().subList(0, common)), tag + " board changed");
        if (v.board().size() > board.size()) board = v.board();
        int chips = 0, pot = 0;
        for (var seat : v.seats()) {
            int id = seat.seatId();
            chips += seat.balance() + seat.invested();
            pot += seat.invested();
            if (v.pot() == 0) stable(closing, id, seat.balance(), tag + " closing");
            else stable(opening, id, seat.balance() + seat.invested(), tag + " opening");
            if (v.result().isPresent()) {
                var change = v.result().get().changes().get(id);
                stable(opening, id, seat.balance() - change.net(), tag + " net");
            }
            Integer carry = key.number == 1 ? Integer.valueOf(HoldemMatch.INITIAL_STACK)
                    : previous == null ? null : previous.closing.get(id);
            check(carry == null || !opening.containsKey(id) || carry.equals(opening.get(id)), tag + " carry");
        }
        check(chips == 2 * HoldemMatch.INITIAL_STACK && pot == v.pot(), tag + " chip conservation");
    }

    private static void checkBoard(HoldemState s, String tag) {
        var v = s.view();
        check(s.self() == -1 && s.token() == 0 && s.revision() == 0 && s.decision().isEmpty()
                && !s.canResume() && !s.canClear() && !s.managementDialog() && s.drivers().maidIds().isEmpty()
                && s.ready().equals(HoldemReady.NONE) && v.ownCards().isEmpty() && v.showdown().isEmpty()
                && v.result().isEmpty() && v.score().isEmpty() && (v.pot() != 0 || s.seconds() == 0), tag + " leak");
    }

    private void personal(String side, HoldemState s, String tag) {
        var v = s.view();
        String name = switch (side) {
            case "a", "server-a" -> "TableA";
            case "b", "server-b" -> "TableB";
            default -> throw new IllegalArgumentException(side);
        };
        check(name.equals(s.names().get(s.self())) && v.ownCards().size() == 2
                && !s.drivers().absent().contains(s.self()), tag + " identity");
        stable(holes, s.self(), v.ownCards(), tag + " own cards");
        check(s.decision().isPresent() == (s.actor() == s.self()) && v.result().isPresent() == (v.pot() == 0),
                tag + " decision/result");
        var ready = s.ready();
        boolean reading = v.result().filter(r -> s.seconds() > 0 && s.seconds() * 1000 <= r.readingMillis()).isPresent();
        check(ready.total() == (reading ? 2 - s.drivers().absent().size() : 0)
                && (s.token() != 0) == (s.decision().isPresent() || !s.paused() && reading && !ready.self()),
                tag + " readiness");

        // 旧档可能缺少发牌动画标记。全下且双方投入已匹配才允许在结算前同时亮牌。
        boolean both = v.seats().stream().noneMatch(HoldemView.Seat::folded);
        boolean locked = v.seats().stream().anyMatch(row -> row.balance() == 0)
                && v.seats().get(0).invested() == v.seats().get(1).invested();
        boolean reveal = both && (v.result().isPresent() || locked);
        check(reveal ? s.actor() == -1 && v.showdown().keySet().equals(s.names().keySet())
                : v.showdown().isEmpty(), tag + " showdown scope");
        v.showdown().forEach((id, cards) -> {
            check(cards.size() == 2, tag + " shown cards");
            stable(holes, id, cards, tag + " changed showdown");
        });
        var distinct = new HashSet<>(board);
        holes.values().forEach(distinct::addAll);
        check(distinct.size() == board.size() + 2 * holes.size(), tag + " duplicate card");
        v.result().ifPresent(now -> {
            check(result == null || result.equals(now), tag + " changed result");
            result = now;
            if (verified.add(side)) verify(side, s);
        });
        v.score().ifPresent(score -> check(result != null && result.readingMillis() == 0
                && score.hands() == v.handNumber() && score.balances().equals(closing)
                && score.net().keySet().equals(closing.keySet()) && v.seats().stream().allMatch(seat ->
                score.net().get(seat.seatId()) == seat.balance() - HoldemMatch.INITIAL_STACK), tag + " score"));
    }

    private void verify(String side, HoldemState s) {
        var v = s.view();
        String key = "side=" + side + " round=" + s.roundId() + " hand=" + v.handNumber();
        check(result.changes().keySet().equals(s.names().keySet()) && result.pools().size() == 1, key + " result seats");
        var pool = result.pools().get(0).pot();
        int net = 0;
        for (var seat : v.seats()) {
            int id = seat.seatId();
            var c = result.changes().get(id);
            check(pool.eligible().contains(id) != seat.folded() && c.won() == pool.awards().getOrDefault(id, 0)
                    && (c.invested() - c.refund()) * 2 == pool.amount() && c.balance() == seat.balance()
                    && c.won() + c.refund() - c.invested() == c.net(), key + " payment " + id);
            net += c.net();
            LOG.info("[G5C] MONEY {} seat={} paid={} refund={} won={} net={} balance={}",
                    key, id, c.invested(), c.refund(), c.won(), c.net(), c.balance());
        }
        check(net == 0, key + " net");
    }

    private void log(Channel channel, HoldemState s, String tag) {
        // at 是相对当前动画的偏移，跨阶段和读档都会平移。重启后允许从最近四条中途接续。
        long last = 0;
        for (var row : s.motion().actions()) {
            last = row.id();
            String action = "id=" + last + " seat=" + row.seat() + " kind=" + row.kind()
                    + " amount=" + row.amount() + " paid=" + row.paid() + " source=" + row.source();
            stable(events, last, action, tag + " changed event " + last);
            if (last > through.getOrDefault(channel, 0L)) {
                LOG.info("[G5C] ACT {} {}", tag, action);
                through.put(channel, last);
            }
        }
        var v = s.view();
        String shown = v.showdown().keySet().stream().sorted().map(id -> id + ":" + cards(v.showdown().get(id)))
                .collect(Collectors.joining("/"));
        String seats = v.seats().stream().map(row -> row.seatId() + ":" + row.balance() + ":" + row.invested()
                + ":" + row.paidThisRound() + ":" + row.folded()).collect(Collectors.joining(","));
        String line = tag + " self=" + s.self() + " own=" + cards(v.ownCards()) + " shown=" + (shown.isEmpty() ? "-" : shown)
                + " board=" + cards(v.board()) + " dealer=" + v.dealer() + " pot=" + v.pot() + " actor=" + s.actor()
                + " paused=" + s.paused() + " decision=" + s.decision().isPresent() + " ready=" + s.ready().count()
                + "/" + s.ready().total() + "/" + s.ready().self() + " result=" + v.result().isPresent()
                + " score=" + v.score().isPresent() + " absent=" + ids(s.drivers().absent())
                + " managed=" + ids(s.drivers().managed()) + " seats=" + seats + " last=" + last;
        if (!line.equals(LAST.put(channel, line))) LOG.info("[G5C] VIEW {}", line);
    }

    private static String cards(List<HoldemCard> cards) {
        return cards.isEmpty() ? "-" : cards.stream().map(HoldemCard::id).collect(Collectors.joining(","));
    }

    private static String ids(Set<Integer> ids) {
        return ids.isEmpty() ? "-" : ids.stream().sorted().map(String::valueOf).collect(Collectors.joining(","));
    }

    private static <K, V> void stable(Map<K, V> seen, K key, V value, String detail) {
        V old = seen.putIfAbsent(key, value);
        check(old == null || old.equals(value), detail);
    }
}
