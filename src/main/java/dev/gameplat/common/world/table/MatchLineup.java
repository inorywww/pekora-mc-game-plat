package dev.gameplat.common.world.table;

import dev.gameplat.engine.GameDefinition;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;
import dev.gameplat.engine.room.GameRoom.Member;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** 一次开局的独立阵容。临时席位不加入准备房间，失败、重开时无需逐席撤销。 */
record MatchLineup(List<Member> members, Map<UUID, String> names, ComputerRoster computers) {

    static MatchLineup create(GameDefinition game, List<Member> players, Map<UUID, String> names,
                              int chairMask, boolean fill, RandomGenerator appearances) {
        return create(game, players, names, chairMask, fill, appearances, Set.of());
    }

    static MatchLineup create(GameDefinition game, List<Member> players, Map<UUID, String> names,
                              int chairMask, boolean fill, RandomGenerator appearances, Set<UUID> maids) {
        if (game.equals(TexasHoldem.GAME) && (fill || !maids.isEmpty())) {
            throw new IllegalArgumentException("Holdem currently requires human players");
        }
        var seats = new BitSet();
        var participants = new HashSet<UUID>();
        var maidSeats = new HashMap<Integer, UUID>();
        var members = new ArrayList<>(players);
        var labels = new HashMap<>(names);
        int free = chairMask;
        var chairs = BuiltInGames.chairs(game.id());
        if (players.isEmpty() || !BuiltInGames.REGISTRY.contains(game) || !chairs.acceptsMask(chairMask)) {
            throw new IllegalArgumentException("Invalid starting room");
        }
        for (Member player : players) {
            int chair = 1 << player.chairIndex();
            if (!chairs.contains(player.chairIndex()) || (free & chair) == 0
                    || player.seatId() < 0 || seats.get(player.seatId()) || !names.containsKey(player.playerId())
                    || !participants.add(player.playerId())) {
                throw new IllegalArgumentException("Missing or duplicate participant");
            }
            if (maids.contains(player.playerId())) maidSeats.put(player.seatId(), player.playerId());
            free &= ~chair;
            seats.set(player.seatId());
        }
        // 在途女仆不能占席，只有女仆在座也不能发牌。
        if (maidSeats.size() != maids.size() || maidSeats.size() == players.size()) {
            throw new IllegalArgumentException("Invalid seated maids or missing human player");
        }

        var computers = new HashMap<Integer, ComputerAppearance>();
        if (fill) {
            // 按实际可用方向填空，沿用真人与女仆原有逻辑席号，斗地主可能还有第四把空椅。
            var pool = new ArrayList<>(List.of(ComputerAppearance.values()));
            int limit = game.playerLimitForChairs(Integer.bitCount(chairMask));
            while (free != 0 && members.size() < limit) {
                int chair = Integer.numberOfTrailingZeros(free);
                free &= ~(1 << chair);
                int seat = seats.nextClearBit(0);
                seats.set(seat);
                var appearance = pool.remove(appearances.nextInt(pool.size()));
                UUID id = UUID.randomUUID();
                members.add(new Member(id, chair, seat));
                labels.put(id, appearance.publicName());
                computers.put(seat, appearance);
            }
        }
        if (!game.supportsPlayerCount(members.size())) throw new IllegalArgumentException("Invalid match size");
        return new MatchLineup(List.copyOf(members), Map.copyOf(labels), new ComputerRoster(computers, maidSeats));
    }
}
