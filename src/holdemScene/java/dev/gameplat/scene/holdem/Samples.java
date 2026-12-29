package dev.gameplat.scene.holdem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static dev.gameplat.scene.holdem.DemoFrame.Panel;

/** 只读分镜。按手算例复原到任意毫秒，切换机位、倒放和重复播放不改变投入。 */
final class Samples {
    private static final List<String> RIVER = List.of("clubs_a", "diamonds_k", "spades_q", "hearts_j", "clubs_2");
    private static final List<String> QUADS = List.of("clubs_9", "diamonds_9", "spades_k", "hearts_5", "clubs_2");
    private static final String[] NAMES = {"木兰", "椰子", "小森", "青禾", "月白", "橙子汽水和会飞的北极熊", "竹影", "松风"};
    private static final List<List<String>> HOLES = List.of(
            List.of("clubs_4", "hearts_4"), List.of("hearts_10", "diamonds_3"),
            List.of("spades_10", "diamonds_8"), List.of("clubs_9", "diamonds_9"),
            List.of("spades_6", "clubs_j"), List.of("hearts_a", "hearts_q"),
            List.of("clubs_8", "diamonds_6"), List.of("diamonds_a", "hearts_7"));
    private static final List<List<String>> HEADS = List.of(List.of("hearts_k", "diamonds_k"),
            List.of("hearts_9", "spades_9"));
    private record Move(int at, int seat, int total, String text) {}
    private static final List<Move> TWO = List.of(
            new Move(5400, 0, 1000, "庄家全下到 1000"), new Move(6400, 1, 1000, "全下跟注 980"));
    private static final List<Move> FOUR = List.of(
            new Move(2200, 3, 40, "加注到 40"), new Move(3400, 0, 40, "跟注 40"),
            new Move(4600, 1, 40, "跟注 30"), new Move(6000, 2, 40, "跟注 20"),
            new Move(8500, 1, 101, "全下 61"), new Move(8840, 2, 201, "加注到 161"),
            new Move(9180, 3, 201, "跟注 161"), new Move(9500, 0, -1, "庄家弃牌"));
    private static final List<Move> EIGHT = List.of(
            new Move(2000, 3, 20, "跟注 20"), new Move(2400, 4, -1, "弃牌"), new Move(2600, 5, -1, "弃牌"),
            new Move(2800, 6, -1, "弃牌"), new Move(3000, 7, -1, "弃牌"),
            new Move(3400, 0, 100, "庄家加注到 100"), new Move(4200, 1, 100, "小盲全下"),
            new Move(5000, 2, 200, "大盲全下到 200"), new Move(5800, 3, 300, "全下到 300"),
            new Move(6600, 0, 300, "庄家跟注 200"));

    static int duration(int n) {
        return 12_600 + 3000 + (n == 2 ? 0 : n == 4 ? 1000 : 2000);
    }

    static DemoFrame at(int n, int viewer, int ms) {
        // 双人随本人转动；多人固定座位，换镜只切接收者。
        int[] chairs = switch (n) {
            case 2 -> new int[]{viewer, (viewer + 4) % 8};
            case 4 -> new int[]{3, 5, 6, 7};
            case 8 -> new int[]{3, 4, 5, 6, 7, 0, 1, 2};
            default -> throw new IllegalArgumentException();
        };
        var moves = n == 2 ? TWO : n == 4 ? FOUR : EIGHT;
        var stacks = n == 2 ? new int[]{1000, 1000} : n == 4 ? new int[]{1000, 101, 1899, 1000}
                : new int[]{3400, 100, 200, 300, 1000, 1000, 1000, 1000};
        int[] invested = new int[n];
        int[] paid = new int[n];
        boolean[] folded = new boolean[n];
        int small = n == 2 ? 0 : 1;
        invested[small] = paid[small] = 10;
        invested[small + 1] = paid[small + 1] = 20;
        int actor = -1, since = 2000, pushing = -1;
        float push = 0;
        String action = ms < 2000 ? "发底牌" : "翻牌前";
        for (var move : moves) {
            int s = move.seat;
            if (move.at > ms) {
                if (move.at > 8000) since = Math.max(8420, since);
                if (ms >= since) actor = chairs[s];
                break;
            }
            if (move.total < 0) folded[s] = true;
            else {
                invested[s] = move.total;
                paid[s] = move.total - (move.at > 8000 ? 40 : 0);
            }
            action = move.text;
            since = move.at;
            float t = (ms - since) / (move.at > 8000 ? 300f : 400f);
            pushing = move.total >= 0 && t < 1 ? chairs[s] : -1;
            push = Math.min(1, t);
        }

        if (ms >= 7500) {
            for (int i = 0; i < n; i++) paid[i] = n == 4 && ms < 9980 ? Math.max(0, invested[i] - 40) : 0;
        }
        float collect = ms >= 7000 && ms < 7500 ? (ms - 7000) / 500f :
                n == 4 && ms >= 9560 && ms < 9980 ? (ms - 9560) / 420f : 0;
        int count = ms < 8000 ? 0 : ms < 10000 ? 3 : ms < 12000 ? 4 : 5;
        String street = switch (count) {
            case 0 -> "翻牌前";
            case 3 -> "翻牌";
            case 4 -> "转牌";
            default -> "河牌";
        };
        boolean show = ms >= (n == 4 ? 12600 : 7000);
        if (ms >= 7000 && ms < 8000) action = show ? "全下摊牌" : "收注";
        if (ms >= 8000 && (ms < 8500 || n != 4 || ms >= 10000)) action = street;
        if (n == 4 && (ms >= 10400 && ms < 11900 || ms >= 12400 && ms < 12600)) action = "双方过牌";
        Panel panel = n != 2 || ms < 2500 || ms >= 5400 ? Panel.NONE : ms < 4200 ? Panel.AMOUNT : Panel.CONFIRM;

        List<Map<Integer,Integer>> pools = switch (n) {
            case 2 -> List.of(Map.of(chairs[1], 2000));
            case 4 -> List.of(Map.of(5, 172, 6, 171), Map.of(6, 200));
            default -> List.of(Map.of(4, 200, 5, 200), Map.of(5, 300), Map.of(6, 200));
        };
        int elapsed = ms - 12600;
        int pool = elapsed < 0 ? 0 : Math.min(pools.size(), 1 + elapsed / 1500);
        float payout = pool == 0 ? 0 : Math.min(1, (elapsed - (pool - 1) * 1500) / 1000f);
        var awards = pool == 0 ? Map.<Integer,Integer>of() : pools.get(pool - 1);
        int pot = Arrays.stream(invested).sum();
        if (pool > 0) {
            action = pool == 1 ? (n == 2 ? "四条胜出" : "主池平分") : "边池 " + (pool - 1);
            for (int i = 0; i < n; i++) {
                for (int k = 0; k < pool; k++) {
                    if (k == pool - 1 && payout < 1) break;
                    int win = pools.get(k).getOrDefault(chairs[i], 0);
                    stacks[i] += win;
                    pot -= win;
                }
            }
        }
        var seats = new ArrayList<DemoFrame.Seat>();
        for (int k = 1; k <= n; k++) {
            int i = k % n;
            int chair = chairs[i];
            seats.add(new DemoFrame.Seat(chair, NAMES[chair], stacks[i] - invested[i], paid[i], invested[i],
                    folded[i], (n == 2 ? HEADS : HOLES).get(i)));
        }
        return new DemoFrame(ms, duration(n), viewer, chairs[0], actor, since, street, action, List.copyOf(seats),
                (n == 2 ? QUADS : RIVER).subList(0, count), pot, pot - Arrays.stream(paid).sum(), panel,
                pushing, push, collect, show, pool, pools.size(), awards, payout);
    }
}
