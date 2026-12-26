package dev.gameplat.common.game.doudizhu.sync;

import dev.gameplat.common.game.doudizhu.network.DoudizhuView;
import dev.gameplat.common.game.doudizhu.session.DoudizhuSession;
import dev.gameplat.engine.control.ComputerAppearance;
import dev.gameplat.engine.control.ComputerRoster;
import dev.gameplat.engine.games.colorcards.Presence;
import dev.gameplat.engine.room.GameRoom.Member;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;

import static org.junit.Assert.*;

public class DoudizhuPermissionsTest {
    private final UUID host = UUID.randomUUID(), guest = UUID.randomUUID(), maid = UUID.randomUUID();
    private final UUID viewer = UUID.randomUUID();
    private long now;
    private final DoudizhuSession game = DoudizhuSession.start(UUID.randomUUID(),
            List.of(new Member(host, 0, 7), new Member(guest, 2, 3), new Member(maid, 3, 9)),
            Map.of(host, "甲", guest, "乙", maid, "小白"), new ComputerRoster(Map.of(), Map.of(9, maid)),
            12, () -> now, () -> {}, () -> {});

    private Optional<DoudizhuView> project(boolean op, BiPredicate<UUID, UUID> team) {
        var board = DoudizhuViews.board(ResourceLocation.tryParse("minecraft:overworld"), BlockPos.ZERO, game);
        return DoudizhuViews.project(game, board, viewer, false, op, team, team);
    }

    @Test
    public void neitherAMaidNorItsComputerReplacementCanGrantManagement() {
        var checked = new HashSet<UUID>();
        BiPredicate<UUID, UUID> onlyMaid = (actor, holder) -> {
            checked.add(holder);
            return maid.equals(holder);
        };
        assertTrue(project(false, onlyMaid).isEmpty());
        assertTrue(game.replaceMaid(9, ComputerAppearance.CAT));
        assertTrue(project(false, onlyMaid).isEmpty());
        assertEquals(Set.of(host, guest), checked);
        assertTrue(project(true, (a, b) -> false).orElseThrow().canClear());
    }

    @Test
    public void temporarilyManagedHumanStillGrantsClearAndOfflineReplacementToTheirTeam() {
        assertTrue(game.updatePresence(guest, Presence.OFFLINE));
        now = 5000;
        game.serverTick();
        assertTrue(game.isManaged(3));
        var view = project(false, (a, b) -> guest.equals(b)).orElseThrow();
        assertTrue(view.canClear());
        assertEquals(List.of(3), view.replacements());
        assertTrue(view.hand().isEmpty());
        assertTrue(project(false, (a, b) -> false).isEmpty());
    }
}
