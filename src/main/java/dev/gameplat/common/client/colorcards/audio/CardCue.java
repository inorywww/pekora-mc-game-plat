package dev.gameplat.common.client.colorcards.audio;

import dev.gameplat.forge.GamePlat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/** 资源键只在客户端解析。方块声使用世界坐标，其他提示直接在接收者本机播放。 */
public enum CardCue {
    DRAW("draw", SoundSource.BLOCKS, .55f),
    PLACE("place", SoundSource.BLOCKS, .50f),
    SODA("soda", SoundSource.BLOCKS, .61f),
    SHIELD("shield", SoundSource.BLOCKS, .61f),
    TURN("turn", SoundSource.PLAYERS, .48f),
    RESPOND("respond", SoundSource.PLAYERS, .54f),
    WARNING("warning", SoundSource.PLAYERS, .48f),
    ANNOUNCE("announce", SoundSource.PLAYERS, .45f),
    WIN("win", SoundSource.PLAYERS, .57f),
    END("end", SoundSource.PLAYERS, .50f);

    final ResourceLocation id;
    final SoundSource source;
    final float volume;

    CardCue(String name, SoundSource source, float volume) {
        this.id = ResourceLocation.tryBuild(GamePlat.MOD_ID, "color_cards." + name);
        this.source = source;
        this.volume = volume;
    }
}
