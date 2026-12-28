package dev.gameplat.forge.client;

import dev.gameplat.common.client.colorcards.tabletop.render.TabletopRenderer;
import dev.gameplat.common.client.doudizhu.DoudizhuRenderer;
import dev.gameplat.common.client.texasholdem.HoldemRenderer;
import dev.gameplat.engine.GameId;
import dev.gameplat.engine.games.colorcards.rules.ColorCards;
import dev.gameplat.engine.games.doudizhu.Doudizhu;
import dev.gameplat.engine.games.texasholdem.TexasHoldem;
import dev.gameplat.engine.registry.BuiltInGames;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import org.junit.Test;

import static org.junit.Assert.*;

public class TableRendererRegistrationTest {
    @Test
    public void selectsByIdWithoutFallbackAndRecreatesRenderersOnReload() {
        // 只验证实例分派，不绘制，字体、雷电材质和模型无需启动游戏。
        var context = new BlockEntityRendererProvider.Context(null, null, null, null, null, null);
        var first = TableRendererRegistration.renderers(context, null);
        assertEquals(BuiltInGames.REGISTRY.ids(), first.keySet());
        assertTrue(first.get(ColorCards.GAME.id()) instanceof TabletopRenderer);
        assertTrue(first.get(Doudizhu.GAME.id()) instanceof DoudizhuRenderer);
        assertTrue(first.get(TexasHoldem.GAME.id()) instanceof HoldemRenderer);
        assertNull(first.get(new GameId("unknown")));
        var reloaded = TableRendererRegistration.renderers(context, null);
        for (var id : first.keySet()) assertNotSame(first.get(id), reloaded.get(id));
    }
}
