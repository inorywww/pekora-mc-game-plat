package dev.gameplat.common.client.doudizhu;

import dev.gameplat.common.client.ui.UiTexture;
import dev.gameplat.engine.games.doudizhu.cards.PokerCard;
import dev.gameplat.engine.games.doudizhu.cards.Rank;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;

/** 只映射已知的牌。缺少独立牌面时使用点数、花色和双色文字，双王跟随游戏语言。 */
public record PokerFace(Optional<ResourceLocation> texture, Component label, int ink) {
    private static final int RED = 0xFFAC3830;
    private static final int BLACK = 0xFF302E2B;

    record Corner(String top, String bottom) {}

    /** 缺图时桌面与 HUD 共用两行窄角标。长译名使用首字与 J。 */
    Corner corner(PokerCard card) {
        String text = label.getString();
        boolean joker = card.rank().isJoker();
        if (joker && text.isBlank()) text = card.rank().name();
        int split = joker ? text.offsetByCodePoints(0, 1) : text.length() - 1;
        return new Corner(text.substring(0, split),
                joker && text.codePointCount(0, text.length()) != 2 ? "J" : text.substring(split));
    }

    public static PokerFace resolve(PokerCard card) {
        return resolve(card, id -> Minecraft.getInstance().getResourceManager().getResource(id).isPresent());
    }

    static PokerFace resolve(PokerCard card, Predicate<ResourceLocation> available) {
        var id = ResourceLocation.tryBuild(GamePlat.MOD_ID, "textures/gui/doudizhu/cards/" + card.id() + ".png");
        var texture = UiTexture.resolve(available, id);
        if (card.rank().isJoker()) {
            var label = Component.translatable("gui.pekora_game_plat.doudizhu." + card.id());
            return new PokerFace(texture, label, card.rank() == Rank.BIG_JOKER ? RED : BLACK);
        }
        String rank = card.rank().id().toUpperCase(Locale.ROOT);
        return switch (card.suit()) {
            case SPADES -> new PokerFace(texture, Component.literal(rank + "♠"), BLACK);
            case HEARTS -> new PokerFace(texture, Component.literal(rank + "♥"), RED);
            case CLUBS -> new PokerFace(texture, Component.literal(rank + "♣"), BLACK);
            case DIAMONDS -> new PokerFace(texture, Component.literal(rank + "♦"), RED);
            case NONE -> throw new IllegalArgumentException("Missing suit for " + card.id());
        };
    }
}
