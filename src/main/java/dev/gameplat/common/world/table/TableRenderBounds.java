package dev.gameplat.common.world.table;

import dev.gameplat.common.world.table.layout.TableFootprint;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

import java.util.Map;
import java.util.function.Function;

/** 方块实体在两端共用，只注册几何范围，不加载客户端渲染器。 */
public final class TableRenderBounds {
    private static final Map<GameId, Function<BlockPos, AABB>> BOUNDS = BuiltInGames.REGISTRY.bind(Map.of(
            // 八席上方的雷云、传递弧线和云尾。
            ColorCards.GAME, center -> new AABB(center).inflate(5.5, 0, 5.5).expandTowards(0, 7.0, 0),
            // 席前标记和牌桌周围的动画。
            Doudizhu.GAME, center -> tabletop(center).inflate(1.25, 0, 1.25).expandTowards(0, 0.75, 0),
            // 两种朝向都包含长轴两端的座位与发牌高度。
            TexasHoldem.GAME, center -> new AABB(center).inflate(3, 0, 3).expandTowards(0, 1.25, 0)));

    private TableRenderBounds() {}

    static AABB forGame(GameId id, BlockPos center) {
        var bounds = BOUNDS.get(id);
        return bounds == null ? new AABB(center) : bounds.apply(center);
    }

    public static AABB tabletop(BlockPos center) {
        // 最高牌心约 1.40 格，翻面时再预留放大后半对角线约 0.31 格。
        var area = TableFootprint.CARD;
        return new AABB(center).inflate(area.halfWidth(), 0, area.halfDepth()).expandTowards(0, 0.75, 0);
    }
}
