package dev.gameplat.common.client.colorcards.card;

import dev.gameplat.common.client.ui.UiTexture;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.engine.games.colorcards.view.PublicPiles;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * 集中解析四色牌正面与牌背资源路径并按牌缓存存在性。
 * 资源包可逐张覆盖任意牌面；缺失时按牌回退程序绘制，资源重载时刷新缓存。
 */
public final class CardTextures {
    private static final String CARD_PREFIX = "textures/gui/color_cards/cards/";
    private static final ResourceLocation BACK = ResourceLocation.tryBuild(
            GamePlat.MOD_ID, "textures/gui/color_cards/card_back.png");

    private static final ResourceLocation HIDDEN = ResourceLocation.tryBuild(
            GamePlat.MOD_ID, "textures/gui/color_cards/card_hidden.png");

    private CardTextures() {}

    public static ResourceLocation hiddenLocation() {
        return HIDDEN;
    }

    public static Optional<ResourceLocation> resolveHidden() {
        return resolve(Minecraft.getInstance().getResourceManager(), HIDDEN);
    }

    /** 稳定牌面贴图路径：同牌面副本共用同一路径，不随副本号或语言变化。 */
    public static ResourceLocation faceLocation(Card card) {
        String id = card.id();
        String colorAndFace = id.substring(0, id.lastIndexOf('/'));
        return ResourceLocation.tryBuild(GamePlat.MOD_ID, CARD_PREFIX + colorAndFace + ".png");
    }

    // 副本号仅满足共用贴图接口，不能从公共视图推断真实副本。牌型和符号保留原始身份，展示色单独传给贴图和底色。
    public static Card textureCard(PublicPiles piles) {
        var color = switch (piles.kind()) {
            case WILD, WILD_DRAW_FOUR, SHIELD, LIGHTNING, WHEEL -> CardColor.NONE;
            default -> piles.faceColor();
        };
        return new Card(color, piles.kind(), piles.number(), 1);
    }

    // 覆盖图是整张不透明牌面。有指定色时不能用无色图覆盖程序底色。
    public static ResourceLocation tabletopLocation(Card card, CardColor displayColor) {
        if (displayColor == card.color()) return faceLocation(card);
        String id = card.id();
        String face = id.substring(id.indexOf('/') + 1, id.lastIndexOf('/'));
        return ResourceLocation.tryBuild(GamePlat.MOD_ID,
                CARD_PREFIX + displayColor.name().toLowerCase(Locale.ROOT) + "/" + face + ".png");
    }

    public static ResourceLocation backLocation() {
        return BACK;
    }

    public static Optional<ResourceLocation> resolveFace(Card card) {
        return resolve(Minecraft.getInstance().getResourceManager(), faceLocation(card));
    }

    public static Optional<ResourceLocation> resolveBack() {
        return resolve(Minecraft.getInstance().getResourceManager(), BACK);
    }

    public static Optional<ResourceLocation> resolve(ResourceManager manager, ResourceLocation location) {
        return resolve(loc -> manager.getResource(loc).isPresent(), location);
    }

    static Optional<ResourceLocation> resolve(Predicate<ResourceLocation> probe, ResourceLocation location) {
        return UiTexture.resolve(probe, location);
    }

    public static void clearCache() {
        UiTexture.clearCache();
    }
}
