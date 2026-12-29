package dev.gameplat.scene.holdem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 仅用于隔离场景。座位沿用图稿的椅号，世界坐标使用从零开始的下标。 */
enum SettlementScene {
    SPLIT(0, 1, 4, 20, List.of("clubs_a", "diamonds_k", "spades_q", "hearts_j", "clubs_2"),
            new Row("甲", 1000, 60, 0, 0),
            new Row("你", 1000, 160, 200, 0, "hearts_10", "diamonds_3"),
            new Row("丙", 1000, 20, 0, 0),
            new Row("丁", 1000, 160, 200, 0, "spades_10", "diamonds_8")),
    FOLD(7, 7, 1, 12, List.of(),
            new Row("狼", 1000, 10, 0, 0), new Row("猫", 1000, 20, 0, 0),
            new Row("僵尸", 1000, 0, 0, 0), new Row("村民", 1000, 0, 0, 0),
            new Row("猪灵", 1000, 0, 0, 0), new Row("骷髅", 1000, 0, 0, 0),
            new Row("苦力怕", 1000, 0, 0, 0), new Row("你", 1000, 80, 50, 60)),
    FINAL(0, 1, 0, 0, List.of("clubs_9", "spades_7", "diamonds_4", "clubs_2", "spades_j"),
            new Row("甲", 1680, 0, 0, 0),
            new Row("你", 880, 40, 80, 0, "hearts_a", "spades_a"),
            new Row("猫", 40, 40, 0, 0, "diamonds_k", "hearts_k"),
            new Row("丁", 1400, 0, 0, 0));

    record Row(String name, int before, int invested, int won, int refund, List<String> cards) {
        Row(String name, int before, int invested, int won, int refund, String... cards) {
            this(name, before, invested, won, refund, List.of(cards));
        }
        int net() { return won + refund - invested; }
        int balance() { return before + net(); }
    }

    final int dealer, viewer, humans, seconds, pot;
    final List<String> board;
    final List<Row> rows;
    final Map<Integer, Integer> winners;
    final WinningFive best;
    final List<String> winningCards;

    SettlementScene(int dealer, int viewer, int humans, int seconds, List<String> board, Row... seats) {
        this.dealer = dealer;
        this.viewer = viewer;
        this.humans = humans;
        this.seconds = seconds;
        this.board = board;
        rows = List.of(seats);
        var amounts = new java.util.HashMap<Integer, Integer>();
        for (int i = 0; i < seats.length; i++) if (seats[i].won > 0) amounts.put(i, seats[i].won);
        winners = Map.copyOf(amounts);
        // 两个摊牌样本中本人都获胜。平分时也标出另一位赢家实际用到的底牌。
        best = WinningFive.from(board, rows.get(viewer).cards());
        winningCards = winners.keySet().stream()
                .flatMap(i -> WinningFive.ordered(board, rows.get(i).cards()).stream()).distinct().toList();
        pot = winners.values().stream().mapToInt(Integer::intValue).sum();
    }

    int endBetAt() { return this == SPLIT ? 2040 : 1500; }
    int payAt() { return endBetAt() + (this == FOLD ? 1610 : 4080); }
    int readAt() { return payAt() + SettlementMotion.PAY + 140 + SettlementMotion.EXPAND; }

    DemoFrame table(int elapsed, boolean cleared) {
        boolean paying = elapsed >= payAt();
        var motion = new SettlementMotion(this, elapsed);
        float progress = motion.pay();
        var seats = new ArrayList<DemoFrame.Seat>();
        if (!cleared || this != FINAL) {
            for (int i = 0; i < rows.size(); i++) {
                var r = rows.get(i);
                int balance = r.balance() - (progress < 1 ? r.won : 0);
                if (this == FOLD && motion.afterBet() < 1020) balance -= r.refund;
                boolean hidden = cleared || r.cards.isEmpty();
                seats.add(new DemoFrame.Seat(i, r.name, balance, 0, r.invested, hidden, r.cards));
            }
        }
        // 复用 T1 已发完牌的世界绘制，退回的部分不进入桌心奖池。
        int worldTime = this == FINAL ? 11500 + elapsed : 15000;
        return new DemoFrame(worldTime, 16800, viewer, cleared ? (dealer + 1) % rows.size() : dealer,
                -1, 0, "", "", seats, cleared ? List.of() : board, pot, paying ? 0 : pot,
                DemoFrame.Panel.NONE, -1, 0, 0, this == FINAL || motion.flip(viewer, 0) >= .5f, 1, 1,
                paying && !cleared && elapsed < payAt() + SettlementMotion.PAY + 550 ? winners : Map.of(), progress);
    }

    /** 只切换预览状态，不发送牌局动作。完整显示时刻是唯一的阅读计时起点。 */
    static final class Playback {
        final SettlementScene scene;
        int elapsed;
        int exit = -1;
        int clicked = -1;
        int ready;

        Playback(SettlementScene scene) { this.scene = scene; }

        void advance(int ms) {
            elapsed = ms;
            if (exit >= 0 || scene == FINAL || ms < scene.readAt()) return;
            int t = readTime();
            // 三位同桌在不同时间准备，留出本人点击后的阅读区间。
            int others = scene == SPLIT ? (t >= 7700 ? 3 : t >= 5300 ? 2 : t >= 1600 ? 1 : 0) : 0;
            ready = others + (clicked >= 0 ? 1 : 0);
            if (ready == scene.humans || remaining() == 0) exit = ms;
        }

        boolean click() {
            if (readTime() < 0 || exit >= 0 || clicked >= 0) return false;
            clicked = elapsed;
            if (scene == FINAL) exit = elapsed;
            else advance(elapsed);
            return true;
        }

        boolean escape() {
            if (scene != FINAL || exit >= 0) return false;
            // 过渡中吞掉 Esc，避免按键穿透到预览客户端的退出操作。
            click();
            return true;
        }

        int readTime() { return elapsed - scene.readAt(); }
        int remaining() { return Math.max(0, scene.seconds - Math.max(0, readTime()) / 1000); }
        int closing() { return exit < 0 ? -1 : elapsed - exit; }
    }
}
