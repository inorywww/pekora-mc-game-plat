package dev.gameplat.common.client.colorcards.card;

import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.card.CardKind;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import org.junit.After;
import org.junit.Test;

import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

public class CardTexturesTest {
    @After
    public void resetTextureCache() {
        CardTextures.clearCache();
    }

    @Test
    public void wheelAndOldShieldSkinsCanBeReplacedAndReloadedIndependently() {
        var wheel = new Card(CardColor.NONE, CardKind.WHEEL, Card.NO_NUMBER, 1);
        var shield = new Card(CardColor.NONE, CardKind.SHIELD, Card.NO_NUMBER, 1);
        var path = CardTextures.faceLocation(wheel);
        var old = CardTextures.faceLocation(shield);
        assertEquals("pekora_game_plat:textures/gui/color_cards/cards/none/wheel.png", path.toString());
        assertNotEquals(old, path);
        assertEquals(path, CardTextures.tabletopLocation(wheel, CardColor.NONE));
        assertEquals(path, CardTextures.faceLocation(new Card(CardColor.NONE, CardKind.WHEEL, Card.NO_NUMBER, 4)));
        assertTrue(CardTextures.resolve(path::equals, path).isPresent());
        assertTrue(CardTextures.resolve(path::equals, old).isEmpty());
        CardTextures.clearCache();
        assertTrue(CardTextures.resolve(old::equals, old).isPresent());
        assertTrue(CardTextures.resolve(old::equals, path).isEmpty());
    }

    @Test
    public void cardTexturesMapAllStandardCardsAndRefreshOnCacheClear() {
        // 124 张标准牌全部映射到稳定合法路径，且同牌面副本共享 60 个唯一正面路径。
        var paths = StandardDeck.cards().stream().map(CardTextures::faceLocation).toList();
        assertEquals(124, paths.size());
        assertEquals(60, Set.copyOf(paths).size());
        assertEquals("pekora_game_plat:textures/gui/color_cards/cards/red/5.png",
                CardTextures.faceLocation(card("red/5/1")).toString());
        assertEquals(CardTextures.faceLocation(card("red/5/1")), CardTextures.faceLocation(card("red/5/2")));
        assertEquals("pekora_game_plat:textures/gui/color_cards/cards/none/wild_draw_four.png",
                CardTextures.faceLocation(card("none/wild_draw_four/1")).toString());
        assertEquals("pekora_game_plat:textures/gui/color_cards/card_back.png",
                CardTextures.backLocation().toString());

        assertEquals("pekora_game_plat:textures/gui/color_cards/card_hidden.png",
                CardTextures.hiddenLocation().toString());
        assertTrue(CardTextures.resolve(loc -> false, CardTextures.hiddenLocation()).isEmpty());
        assertFalse(paths.contains(CardTextures.hiddenLocation()));

        // 资源包仅覆盖红 5 时，其余牌回退空；重载清空缓存后重新探测生效。
        var redFive = CardTextures.faceLocation(card("red/5/1"));
        var blueFive = CardTextures.faceLocation(card("blue/5/1"));
        var overrideEnabled = new AtomicBoolean(true);
        assertTrue(CardTextures.resolve(loc -> overrideEnabled.get() && loc.equals(redFive), redFive).isPresent());
        assertTrue(CardTextures.resolve(loc -> overrideEnabled.get() && loc.equals(redFive), blueFive).isEmpty());

        overrideEnabled.set(false);
        // 缓存未清前保持命中，模拟 F3 + T 清除缓存后立刻回退为程序绘制。
        assertTrue(CardTextures.resolve(loc -> overrideEnabled.get() && loc.equals(redFive), redFive).isPresent());
        CardTextures.clearCache();
        assertTrue(CardTextures.resolve(loc -> overrideEnabled.get() && loc.equals(redFive), redFive).isEmpty());
    }

    private static Card card(String id) {
        return StandardDeck.cards().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
    }
}
