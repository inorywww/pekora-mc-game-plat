package dev.gameplat.common.client.doudizhu.audio;

import dev.gameplat.forge.GamePlat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

import java.util.function.Predicate;

import static net.minecraft.sounds.SoundSource.BLOCKS;
import static net.minecraft.sounds.SoundSource.PLAYERS;

/** 共用音效直接引用四色牌的事件，资源包换声时两款游戏同步生效。 */
enum PokerCue {
    DRAW("color_cards.draw", BLOCKS, .55f),
    PLACE("color_cards.place", BLOCKS, .50f),
    AIRPLANE("doudizhu.airplane", BLOCKS, .55f),
    BOMB("doudizhu.bomb", BLOCKS, .58f),
    ROCKET("doudizhu.rocket", BLOCKS, .58f),
    SPRING("doudizhu.spring", BLOCKS, .52f),
    TURN("color_cards.turn", PLAYERS, .48f),
    WARNING("color_cards.warning", PLAYERS, .48f),
    ANNOUNCE("color_cards.announce", PLAYERS, .45f),
    WIN("color_cards.win", PLAYERS, .57f),
    END("color_cards.end", PLAYERS, .50f);

    final ResourceLocation id;
    final SoundSource source;
    final float volume;

    PokerCue(String name, SoundSource source, float volume) {
        this.id = ResourceLocation.tryBuild(GamePlat.MOD_ID, name);
        this.source = source;
        this.volume = volume;
    }

    boolean enabled(float master, float category, Predicate<ResourceLocation> available) {
        return master > 0 && category > 0 && available.test(id);
    }
}
