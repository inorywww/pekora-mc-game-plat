package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.world.table.layout.TableLayouts;
import dev.gameplat.engine.games.texasholdem.HandResult;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 桌心为原点，+X 向东，+Z 向南。旋转整桌时沿用原实椅号，资金归属始终按逻辑席位。 */
final class HoldemFelt {
    static final Point CENTER = new Point(0, 0);
    static final Point POT = new Point(0, -.49);

    private HoldemFelt() {}

    record Point(double x, double z) {
        Point toward(Point target, float t) {
            if (t == 0) return this;
            if (t == 1) return target;
            float eased = t * t * (3 - 2 * t);
            return new Point(x + (target.x - x) * eased, z + (target.z - z) * eased);
        }
    }

    record Place(Point hand, double sin, double cos) {
        Point local(double right, double inward) {
            return new Point(hand.x + right * cos - inward * sin, hand.z - right * sin - inward * cos);
        }

        Point reserve() { return local(.36, .07); }
        Point bet() { return local(.32, .39); }

        // 从下注堆右侧分出退款，避开保留的跟注额、底牌和端位旁的庄牌。
        Point returning(float travel) { return local(.54, .31).toward(reserve(), travel); }

        Point returnLabel(Point stack) {
            return new Point(stack.x + .23 * cos, stack.z - .23 * sin);
        }

        float yaw() {
            return (float) Math.atan2(sin, cos);
        }
    }

    static Place place(int chair) {
        var pos = TableLayouts.forGame(TexasHoldem.GAME).slot(Direction.NORTH, chair).offset();
        int x = pos.getX(), z = pos.getZ();
        double len = Math.hypot(x, z);
        var hand = new Point(Integer.signum(x) * (z == 0 ? 1.96 : 1.26),
                Integer.signum(z) * (x == 0 ? 1.06 : .76));
        return new Place(hand, x / len, z / len);
    }

    private static int index(HoldemView view, int seat) {
        for (int i = 0; i < view.seats().size(); i++) {
            if (view.seats().get(i).seatId() == seat) return i;
        }
        throw new IllegalArgumentException("Unknown seat");
    }

    // 规则视图只列在场次中的席位，按实椅顺时针排列。单挑也是非庄先拿第一张。
    static int order(HoldemView view, int seat, int pass) {
        int count = view.seats().size();
        return Math.floorMod(index(view, seat) - index(view, view.dealer()) - 1, count) + count * pass;
    }

    static float deal(HoldemView view, float dealt, int seat, int pass) {
        if (dealt >= 1) return 1;
        float cursor = dealt * (view.seats().size() * 2 + 4);
        return Math.max(0, Math.min(1, (cursor - order(view, seat, pass)) / 5));
    }

    static Point dealerAt(HoldemView view, float progress) {
        int current = index(view, view.dealer());
        var button = place(view.seats().get(current).chairIndex()).local(-.36, .07);
        if (progress >= 1) return button;
        int before = Math.floorMod(current - 1, view.seats().size());
        var source = view.handNumber() == 1 ? CENTER
                : place(view.seats().get(before).chairIndex()).local(-.36, .07);
        return source.toward(button, progress);
    }

    static HoldemState forTable(HoldemState board, HoldemState personal) {
        // 私人通道可能晚到一帧，不能把上一手的摊牌贴到下一手或同坐标重放的桌子上。
        if (personal == null || personal.self() < 0
                || !personal.dimension().equals(board.dimension()) || !personal.center().equals(board.center())
                || !personal.tableId().equals(board.tableId()) || !personal.roundId().equals(board.roundId())
                || personal.view().handNumber() != board.view().handNumber()) return board;
        return personal;
    }

    /** 世界牌只从可亮牌列表取牌面，发牌时和摊牌翻转的前半程都只画牌背。 */
    record Hole(String texture, float roll, double lift) {
        static Hole at(HoldemState state, HoldemFrame frame, int seat, int pass, float dealt) {
            var view = state.view();
            var shown = view.showdown().get(seat);
            if (shown == null || shown.size() != 2 || dealt < 1) return new Hole("back", 0, 0);
            // 梭哈补牌期间已公开的牌保持正面，普通摊牌与 HUD 在同一帧换面。
            float t = frame.showdownFlip(state, seat, pass);
            return new Hole(t < .5f ? "back" : shown.get(pass).id(),
                    (t < .5f ? t : t - 1) * 180, .102 * Math.sin(Math.PI * t));
        }
    }

    record Pile(Point at, int amount, float travel) {
        static int count(int amount) {
            return amount > 500 ? 3 : amount > 100 ? 2 : 1;
        }

        static Pile portion(Point at, int amount, int index, int count) {
            return new Pile(at, amount / count + (index < amount % count ? 1 : 0), 0);
        }
    }

    /** 一笔筹码只能位于余额、座前、推注途中和退回途中之一。总奖池不包含已退余额。 */
    record Wager(int reserve, int front, List<Pile> moving, int returning, int label, boolean allIn) {
        static int outside(HoldemView.Seat seat, HoldemFrame frame) {
            if (!frame.swept()) return seat.paidThisRound();
            return frame.collected() < 1 ? frame.collecting().getOrDefault(seat.seatId(), 0) : 0;
        }

        static Wager at(HoldemView.Seat seat, HoldemFrame frame, Chips chips, Point origin, Point destination) {
            int id = seat.seatId();
            int refund = id == frame.refundSeat() && frame.refundLanding() < 1 ? frame.refundAmount() : 0;
            int reserve = seat.balance() - chips.pending().getOrDefault(id, 0) - refund;
            int front = outside(seat, frame);
            if (frame.waitingForRefund()) {
                front += refund;
                refund = 0;
            }
            if (frame.swept() && frame.collected() > 0) return new Wager(reserve, front, List.of(), refund, 0, false);

            int label = front;
            boolean allIn = false;
            List<Pile> moving = List.of();
            // 同一席可能在上一堆尚未落稳时又有新投入。先分给最新一笔，余下才是原有座前筹码。
            var actions = frame.motion().actions();
            for (int i = actions.size() - 1; i >= 0 && front > 0; i--) {
                var row = actions.get(i);
                if (row.seat() != id || row.paid() == 0) continue;
                float progress = frame.pushed(row);
                if (progress >= 1) continue;
                int amount = Math.min(front, row.paid());
                front -= amount;
                allIn |= row.allIn();
                if (progress == 0) {
                    reserve += amount;
                    if (frame.elapsed() < row.at()) label -= amount;
                } else {
                    if (moving.isEmpty()) moving = new ArrayList<>(2);
                    moving.add(new Pile(origin.toward(destination, progress), amount, progress));
                }
            }
            // 旧档只保存这一笔推注，不尝试按余额差推断动作。
            if (actions.isEmpty() && frame.pusher() == id && frame.pushed() < 1 && front > 0) {
                int amount = Math.min(front, frame.added());
                front -= amount;
                moving = List.of(new Pile(origin.toward(destination, frame.pushed()), amount, frame.pushed()));
            }
            return new Wager(reserve, front, moving, refund, label, allIn);
        }
    }

    /** 规则已经入账。桌心减去还在席前的投入，余额减去尚未送达的奖金和退款。 */
    record Chips(int center, Map<Integer, Integer> awards, Map<Integer, Integer> pending) {
        static Chips at(HoldemView view, int pool, float payout, int inFront) {
            if (view.result().isEmpty()) return new Chips(Math.max(0, view.pot() - inFront), Map.of(), Map.of());
            var pools = view.result().get().pools();
            var pending = new HashMap<Integer, Integer>();
            int center = 0;
            for (int i = Math.max(0, pool); i < pools.size(); i++) {
                var pot = pools.get(i).pot();
                if (i != pool || payout == 0) center += pot.amount();
                if (i != pool || payout < 1) {
                    pot.awards().forEach((seat, amount) -> pending.merge(seat, amount, Integer::sum));
                }
            }
            Map<Integer, Integer> awards = pool < 0 || pool >= pools.size() ? Map.of() : pools.get(pool).pot().awards();
            return new Chips(Math.max(0, center - inFront), awards, pending);
        }

        /** 数字在退回、分配途中滚动。实物仍整堆移动，不能把数字的中间值当作第二堆筹码。 */
        int balance(HoldemView.Seat row, HoldemFrame frame) {
            int seat = row.seatId();
            int shown = row.balance() - pending.getOrDefault(seat, 0);
            if (frame.refundSeat() == seat) {
                // 只显示已经到账的整数，最后一枚和桌面合堆同帧出现。
                shown -= frame.refundAmount() - (int) (frame.refundAmount() * frame.refundLanding());
            }
            if (frame.payout() < 1) {
                shown += rolling(awards.getOrDefault(seat, 0), (frame.payout() - 1) * HandResult.PAYOUT_MILLIS + 1200);
            }
            return shown;
        }

        private static int rolling(int amount, float age) {
            float t = Math.max(0, Math.min(1, age / 1200));
            return Math.round(amount * t * t * (3 - 2 * t));
        }

        List<Pile> piles(HoldemState state, HoldemFrame frame) {
            return HoldemPots.at(state, frame, this).piles();
        }

        List<Pile> ordinaryPiles() {
            if (center == 0) return List.of();
            int count = Pile.count(center);
            var piles = new ArrayList<Pile>(count);
            for (int i = 0; i < count; i++) {
                var at = new Point((i - (count - 1) * .5) * .16, POT.z());
                piles.add(Pile.portion(at, center, i, count));
            }
            return piles;
        }
    }
}
