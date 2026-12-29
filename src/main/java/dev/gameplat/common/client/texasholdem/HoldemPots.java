package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.settlement.Pot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static dev.gameplat.common.client.texasholdem.HoldemFelt.*;

/** 每个奖池占固定一格，分完只留标牌。以本人所在桌边朝向排列，端位不会看到一排重叠的标牌。 */
record HoldemPots(List<Pile> piles, List<Marker> markers, List<Integer> eligible) {
    // 牌面外还有筹码半径、堆高和低俯角投影，转弯与预分堆都要留出这条通道。
    private static final double SIDE = 1.09;
    private static final double FRONT = .48;

    record Marker(int index, int amount, Point stack, Point tag, double width, boolean active, boolean paid) {}
    private record Recipient(Place place, int amount) {}

    static HoldemPots at(HoldemState state, HoldemFrame frame, Chips chips) {
        var view = state.view();
        var result = view.result().orElse(null);
        // 收注中只画实际留在桌心的金额。不从局外人的余额、投入或牌面反推分池和资格。
        if (result == null || state.self() < 0 || frame.collected() < 1) {
            return new HoldemPots(chips.ordinaryPiles(), List.of(), List.of());
        }
        int current = frame.activePool(state);
        int size = result.pools().size();
        var viewer = view.seats().stream().filter(seat -> seat.seatId() == state.self()).findFirst().orElseThrow();
        var layout = new Row(place(viewer.chairIndex()).hand(), size);
        var piles = new ArrayList<Pile>();
        var markers = new ArrayList<Marker>();
        for (int i = 0; i < size; i++) {
            var pot = result.pools().get(i).pot();
            boolean paid = i < frame.pool() || i == frame.pool() && frame.payout() >= 1;
            var marker = layout.marker(i, pot.amount(), i == current && !paid, paid);
            markers.add(marker);
            if (paid) continue;
            float split = marker.active() ? frame.separation(state, i) : 0;
            float travel = frame.pool() == i ? frame.payout() : 0;
            if (split > 0 && pot.awards().size() > 1 || travel > 0) {
                layout.send(piles, marker.stack(), view, pot, split, travel);
            } else {
                // 未到分堆阶段只按金额画堆，不提前暴露赢家人数。
                int count = size == 1 ? Pile.count(pot.amount()) : 1;
                for (int n = 0; n < count; n++) {
                    var point = layout.shift(marker.stack(), (n - (count - 1) * .5) * .16 * (1 - split));
                    piles.add(Pile.portion(point, pot.amount(), n, count));
                }
            }
        }
        var eligible = current < 0 || markers.get(current).paid() ? List.<Integer>of()
                : result.pools().get(current).pot().eligible();
        return new HoldemPots(piles, markers, eligible);
    }

    private record Row(Point viewer, int size) {
        private boolean end() { return viewer.z() == 0; }
        private double sign() { return Math.signum(end() ? viewer.x() : viewer.z()); }

        private Point point(double across, double depth) {
            return end() ? new Point(depth * sign(), across * sign()) : new Point(-across * sign(), depth * sign());
        }

        private double across(Point at) {
            return (end() ? at.z() : -at.x()) * sign();
        }

        private Point shift(Point at, double distance) {
            var offset = point(distance, 0);
            return new Point(at.x() + offset.x(), at.z() + offset.z());
        }

        Marker marker(int index, int amount, boolean active, boolean paid) {
            double offset, width, depth, label;
            if (end()) {
                // 端位横向更窄，超过四池分两行。标牌留在筹码与本人底牌之间。
                int row = index / 4;
                int count = Math.min(4, size - row * 4);
                double spacing = .82 / count;
                offset = (index % 4 - (count - 1) * .5) * spacing;
                width = Math.min(.62, spacing * .88);
                depth = size > 4 ? .94 + .36 * row : 1.15;
                label = depth + (size > 4 ? .18 : .34);
            } else {
                // 正面看桌时，庄牌和余额堆挡住离中线约 .4 格的两个位置，优先利用中间及两侧空档。
                int side = size < 3 ? 0 : size < 6 ? 1 : 2;
                int middle = size - 2 * side;
                if (index < side || index >= size - side) {
                    double distance = side == 1 ? .69 : .80 - .21 * Math.min(index, size - index - 1);
                    offset = index < side ? -distance : distance;
                    width = side == 1 ? .30 : .18;
                } else {
                    double spacing = Math.max(.19, .64 / middle);
                    offset = (index - side - (middle - 1) * .5) * spacing;
                    width = .90 * spacing;
                }
                if (viewer.x() != 0) width *= .59;
                depth = .53;
                label = .82;
            }
            // 面朝桌心时，本地横轴的正方向在屏幕左侧。远一点的筹码堆向外补偿透视收窄。
            double stack = !end() && size <= 5 ? offset * 1.20 : offset;
            return new Marker(index, amount, point(-stack, depth), point(-offset, label), width, active, paid);
        }

        void send(List<Pile> piles, Point origin, HoldemView view, Pot pot, float split, float travel) {
            var recipients = new ArrayList<Recipient>();
            for (var seat : view.seats()) {
                int won = pot.awards().getOrDefault(seat.seatId(), 0);
                if (won > 0) recipients.add(new Recipient(place(seat.chairIndex()), won));
            }
            // 只按实椅位置排列发放方向。余数、金额和得主全取服务端结果，不能按画面顺序重分。
            recipients.sort(Comparator.comparingDouble(recipient -> across(recipient.place().reserve())));
            int count = recipients.size();
            for (int i = 0; i < count; i++) {
                var to = recipients.get(i);
                var packed = size == 1 && count <= 3 ? shift(origin, (i - (count - 1) * .5) * .16) : origin;
                var separate = spread(origin, i, count);
                var from = count == 1 ? origin : packed.toward(separate, split);
                // 先到席前，再沿原来的推注路线倒回。直接斜穿桌面会经过其他人的底牌。
                var bet = to.place().bet();
                var at = travel < .75f ? route(from, bet, travel / .75f)
                        : bet.toward(to.place().reserve(), (travel - .75f) * 4);
                piles.add(new Pile(at, to.amount(), travel));
            }
        }

        private Point spread(Point origin, int i, int count) {
            int row = end() ? i / 4 : 0;
            int columns = end() ? Math.min(4, count - row * 4) : count;
            double span = end() ? .82 : 1.74;
            double step = Math.min(.32, span / columns);
            double edge = (span - step * (columns - 1)) / 2;
            double center = Math.max(-edge, Math.min(edge, across(origin)));
            double x = center + (i - row * 4 - (columns - 1) * .5) * step;
            return point(x, end() ? 1.02 + row * .22 : size == 1 ? .53 : FRONT);
        }
    }

    /** 绕过五张公共牌的外接矩形。两点在同一侧时可直达，跨桌时取靠近赢家的外侧。 */
    static Point route(Point start, Point end, float t) {
        if (t == 0 || t == 1 || sameSide(start.x(), end.x(), SIDE) || sameSide(start.z(), end.z(), FRONT)) {
            return start.toward(end, t);
        }
        Point first, last;
        if (Math.abs(start.z()) >= FRONT) {
            double side = Math.copySign(SIDE, end.x());
            first = new Point(side, Math.copySign(FRONT, start.z()));
            last = Math.abs(end.x()) >= SIDE ? first : new Point(side, Math.copySign(FRONT, end.z()));
        } else {
            double side = Math.copySign(FRONT, end.z());
            first = new Point(Math.copySign(SIDE, start.x()), side);
            last = Math.abs(end.z()) >= FRONT ? first : new Point(Math.copySign(SIDE, end.x()), side);
        }
        double a = length(start, first), b = length(first, last), c = length(last, end);
        double traveled = (a + b + c) * t;
        if (traveled < a) return start.toward(first, (float) (traveled / a));
        if (traveled < a + b) return first.toward(last, (float) ((traveled - a) / b));
        return last.toward(end, (float) ((traveled - a - b) / c));
    }

    private static boolean sameSide(double a, double b, double edge) {
        return a >= edge && b >= edge || a <= -edge && b <= -edge;
    }

    private static double length(Point a, Point b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }
}
