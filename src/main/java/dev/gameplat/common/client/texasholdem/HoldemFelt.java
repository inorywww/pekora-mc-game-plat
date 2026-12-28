package dev.gameplat.common.client.texasholdem;

import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.world.table.layout.TableLayouts;
import dev.gameplat.engine.games.texasholdem.HoldemView;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import net.minecraft.core.Direction;

import java.util.HashMap;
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

    // 规则视图只列在场次中的席位，按实椅顺时针排列。单挑也是非庄先拿第一张。
    static float deal(HoldemView view, float dealt, int seat, int pass) {
        if (dealt >= 1) return 1;
        int count = view.seats().size(), button = 0, index = 0;
        for (int i = 0; i < count; i++) {
            int id = view.seats().get(i).seatId();
            if (id == view.dealer()) button = i;
            if (id == seat) index = i;
        }
        int order = Math.floorMod(index - button - 1, count) + count * pass;
        return Math.max(0, Math.min(1, (dealt * (count * 2 + 4) - order) / 5));
    }

    static HoldemState forTable(HoldemState board, HoldemState personal) {
        // 私人通道可能晚到一帧，不能把上一手的摊牌贴到下一手或同坐标重放的桌子上。
        if (personal == null || personal.self() < 0 || personal.view().score().isPresent()
                || !personal.dimension().equals(board.dimension()) || !personal.center().equals(board.center())
                || !personal.tableId().equals(board.tableId()) || !personal.roundId().equals(board.roundId())
                || personal.view().handNumber() != board.view().handNumber()) return board;
        return personal;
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
    }
}
