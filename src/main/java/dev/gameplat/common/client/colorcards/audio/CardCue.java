package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.forge.GamePlat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/** 资源键只在客户端解析。方块声使用世界坐标，其他提示直接在接收者本机播放。 */
public enum CardCue {
    HOVER("hover", .25f),
    RIFFLE("riffle", .30f),
    SELECT("select", .41f),
    DESELECT("deselect", .32f),
    INVALID("invalid", .39f),
    PRESS("press", .42f),
    PETAL("petal", .30f),
    SETTLE("settle", .29f),
    DRAW("draw", SoundSource.BLOCKS, .55f),
    PLACE("place", SoundSource.BLOCKS, .50f),
    WHIP("whip", SoundSource.BLOCKS, .46f),
    TAP("tap", SoundSource.BLOCKS, .48f),
    SLAM("slam", SoundSource.BLOCKS, .61f),
    DEAL("deal", SoundSource.BLOCKS, .46f),
    STACK("stack", SoundSource.BLOCKS, .47f),
    CATCH("catch", SoundSource.BLOCKS, .52f),
    RECYCLE("recycle", SoundSource.BLOCKS, .49f),
    REVERSE("reverse", SoundSource.BLOCKS, .52f),
    STAMP("stamp", SoundSource.BLOCKS, .58f),
    BLOOM("bloom", SoundSource.BLOCKS, .50f), // 保留旧资源键，正常选色只播放对应颜色。
    BLOOM_RED("bloom_red", SoundSource.BLOCKS, .50f),
    BLOOM_YELLOW("bloom_yellow", SoundSource.BLOCKS, .50f),
    BLOOM_BLUE("bloom_blue", SoundSource.BLOCKS, .50f),
    BLOOM_GREEN("bloom_green", SoundSource.BLOCKS, .50f),
    SWIRL("swirl", SoundSource.BLOCKS, .59f),
    TENSION("tension", SoundSource.BLOCKS, .52f),
    THUD("thud", SoundSource.BLOCKS, .55f),
    CLASP("clasp", SoundSource.BLOCKS, .55f),
    COMPRESS("compress", SoundSource.BLOCKS, .51f),
    REBOUND("rebound", SoundSource.BLOCKS, .62f),
    VAULT("vault", SoundSource.BLOCKS, .50f),
    SNAP("snap", SoundSource.BLOCKS, .58f),
    RATCHET("ratchet", SoundSource.BLOCKS, .43f),
    LOCK_ZERO("lock_zero", SoundSource.BLOCKS, .58f),
    LOCK_TWO("lock_two", SoundSource.BLOCKS, .56f),
    LOCK_FOUR("lock_four", SoundSource.BLOCKS, .61f),
    LOCK_EIGHT("lock_eight", SoundSource.BLOCKS, .68f),
    CLOUD("cloud", SoundSource.BLOCKS, .49f),
    STORM_WIND("storm_wind", SoundSource.PLAYERS, .32f),
    CHARGE("charge", SoundSource.BLOCKS, .51f),
    FIZZLE("fizzle", SoundSource.BLOCKS, .49f),
    THUNDER("thunder", SoundSource.BLOCKS, .65f),
    THUNDER_SHORT("thunder_short", SoundSource.BLOCKS, .65f),
    SHIELD("shield", SoundSource.BLOCKS, .61f),
    TURN("turn", SoundSource.PLAYERS, .48f),
    RESPOND("respond", SoundSource.PLAYERS, .54f),
    WARNING("warning", SoundSource.PLAYERS, .48f),
    ANNOUNCE("announce", SoundSource.PLAYERS, .45f),
    WIN("win", SoundSource.PLAYERS, .57f),
    FINISH("finish", SoundSource.PLAYERS, .50f),
    END("end", SoundSource.PLAYERS, .50f);

    final ResourceLocation id;
    final SoundSource source;
    final float volume;
    final boolean gesture;

    static CardCue bloom(CardColor color) {
        return switch (color) {
            case RED -> BLOOM_RED;
            case YELLOW -> BLOOM_YELLOW;
            case BLUE -> BLOOM_BLUE;
            case GREEN -> BLOOM_GREEN;
            case NONE -> throw new IllegalArgumentException("Missing confirmed color");
        };
    }

    // 变化只取决于本地播放次数，不编码手牌、合法动作或是否托管。
    static float pitch(int index) {
        return switch (index % 3) {
            case 1 -> 1.035f;
            case 2 -> .97f;
            default -> 1;
        };
    }

    CardCue(String name, float volume) {
        this(name, SoundSource.PLAYERS, volume, true);
    }

    CardCue(String name, SoundSource source, float volume) {
        this(name, source, volume, false);
    }

    private CardCue(String name, SoundSource source, float volume, boolean gesture) {
        this.gesture = gesture;
        this.id = ResourceLocation.tryBuild(GamePlat.MOD_ID, "color_cards." + name);
        this.source = source;
        this.volume = volume;
    }
}
