package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.game.SeatSession;
import dev.gameplat.common.game.texasholdem.network.HoldemMotion;
import dev.gameplat.common.game.texasholdem.persistence.HoldemNbt;
import dev.gameplat.common.game.texasholdem.session.HoldemSession;
import dev.gameplat.common.world.room.RoomViews;
import dev.gameplat.common.world.table.TableBlockEntity;
import dev.gameplat.common.world.table.TableMatchStorage;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.texasholdem.HoldemCard;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot;
import dev.gameplat.engine.games.texasholdem.HoldemSnapshot.Stake;
import dev.gameplat.engine.games.texasholdem.ai.HoldemStrategy.Intent;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.CENTER;
import static dev.gameplat.devpair.trio.TrioRun.mark;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 第三组独立双端测试。只固定开手快照、牌序和电脑的选择，计时、合法性、投影和推进走正式路径。 */
final class ActionFixture {
    private static final int A = 1;
    static final int B = 5;

    private ActionFixture() {}

    static void load(String name, TableBlockEntity table, ServerPlayer a, ServerPlayer b, List<Member> lineup) {
        boolean eight = name.equals("eight");
        if (eight) {
            // 前两场都是双真人，第三场 B 在桌边检查路过视图。新场次新玩家标识，不借用旧的真人绑定。
            HoldemChecks.leave(b);
            b.teleportTo(CENTER.getX() + 5.5, CENTER.getY(), CENTER.getZ() + 2.5);
        }
        var chairs = switch (name) {
            case "four" -> List.of(1, 2, 3, 5);
            case "duel" -> List.of(1, 5);
            case "eight" -> List.of(0, 1, 2, 3, 4, 5, 6, 7);
            default -> throw new IllegalArgumentException(name);
        };
        var members = new ArrayList<Member>();
        var bots = new HashMap<Integer, ComputerAppearance>();
        var seats = new int[8];
        for (int chair : chairs) {
            var m = lineup.stream().filter(row -> row.chairIndex() == chair).findFirst().orElseThrow();
            seats[chair] = m.seatId();
            if (chair != A && (eight || chair != B)) {
                if (chair == B) m = new Member(UUID.randomUUID(), chair, m.seatId());
                bots.put(m.seatId(), ComputerAppearance.values()[bots.size()]);
            }
            members.add(m);
        }
        var names = eight ? Map.of(a.getUUID(), "TableA") : Map.of(a.getUUID(), "TableA", b.getUUID(), "TableB");
        var state = opening(name, chairs, seats);
        var motion = new HoldemMotion(true, 0, -1, 0, Map.of(), -1, 0);
        var fixture = HoldemSession.restore(table.tableId(), UUID.randomUUID(), members, names,
                new ComputerRoster(bots), state, false, SeatSession.MILLIS, () -> {}, () -> {}, motion, 0);
        var nbt = table.saveWithFullMetadata();
        nbt.put(TableMatchStorage.KEY_MATCH_SNAPSHOT, HoldemNbt.write(fixture));
        fixture.controls().close();
        table.load(nbt);
        RoomViews.inspect(a, table);
        if (!eight) RoomViews.inspect(b, table);
        var active = table.activeSession(HoldemSession.class).orElseThrow();
        check(!active.paused() && active.match().showingDeal() && active.motion().dealing(), "expected opening deal");
        for (int seat : bots.keySet()) {
            var controls = active.controls();
            check(controls.assign(seat, controls.current(seat).orElseThrow(), input -> {
                var intent = switch (input.board().size()) {
                    case 0 -> eight ? new Intent(CALL, 0) : seat == seats[2] ? new Intent(FOLD, 0) : new Intent(RAISE, 60);
                    case 3 -> eight ? new Intent(CHECK, 0) : new Intent(BET, 100);
                    default -> new Intent(CHECK, 0);
                };
                check(input.actions().contains(intent.action()), "unexpected companion choice " + intent);
                LogUtils.getLogger().info("[G3] CPU scene={} seat={} ms={} intent={}",
                        name, seat, active.match().decisionElapsedMillis(), intent);
                return intent;
            }), "companion strategy");
        }
        LogUtils.getLogger().info("[G3] START {} round={} chairs={} bots={}", name, active.roundId(), chairs, bots.size());
        mark(name, active.roundId());
    }

    private static HoldemSnapshot opening(String name, List<Integer> chairs, int[] seats) {
        boolean duel = name.equals("duel"), eight = name.equals("eight");
        int small = eight ? 0 : A, big = duel ? B : eight ? A : 2;
        int actor = duel ? A : eight ? 2 : 3;
        var stakes = new HashMap<Integer, Stake>();
        for (int chair : chairs) {
            int paid = chair == small ? 10 : chair == big ? 20 : 0;
            int stack = duel ? (chair == A ? 1400 : 600) : 1000;
            stakes.put(seats[chair], new Stake(stack, paid, paid, false, false));
        }
        var deck = new ArrayList<>(HoldemCard.deck());
        // 单挑仍由庄左先拿牌。两圈后依次烧一、翻三、烧一、翻一、烧一、翻一。
        if (duel) cards(deck, new int[]{1, 3, 0, 2, 5, 6, 7, 9, 11},
                "spades_a", "hearts_a", "clubs_k", "diamonds_k",
                "clubs_9", "diamonds_7", "spades_2", "hearts_5", "clubs_q");
        else if (!eight) cards(deck, new int[]{0, 4, 2, 6, 9, 10, 11, 13, 15},
                "hearts_10", "diamonds_3", "spades_9", "diamonds_8",
                "clubs_a", "diamonds_k", "spades_q", "hearts_j", "clubs_2");
        else cards(deck, new int[]{1, 9}, "hearts_10", "diamonds_3");
        var round = new HoldemSnapshot.Round(0, seats[big], seats[actor], 20, stakes);
        // 第二手移庄，单挑从 B 移至 A，八人从 6 移至 7。
        return new HoldemSnapshot(eight || duel ? 2 : 1, seats[eight ? 6 : B], deck, round,
                0, HoldemSnapshot.Phase.DEAL, 0);
    }

    private static void cards(List<HoldemCard> deck, int[] slots, String... ids) {
        check(slots.length == ids.length, "deck selection");
        for (int i = 0; i < ids.length; i++) {
            Collections.swap(deck, slots[i], deck.indexOf(HoldemCard.fromId(ids[i])));
        }
    }
}
