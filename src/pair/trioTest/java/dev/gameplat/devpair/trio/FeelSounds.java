package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.tabletop.wheel.WheelMotion;
import dev.gameplat.devpair.trio.crown.CrownCase;
import dev.gameplat.devpair.trio.effects.EffectCase;
import dev.gameplat.devpair.trio.flight.FlightCase;
import dev.gameplat.devpair.trio.penalty.PenaltyCase;
import dev.gameplat.devpair.trio.storm.WheelCase;
import dev.gameplat.engine.games.colorcards.card.CardColor;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static dev.gameplat.devpair.trio.TrioRun.*;

/** 旁听实际播放请求及声源启动，不改声音实例、音量或系统设备。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class FeelSounds {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String PREFIX = "color_cards.";
    private static final Map<CardColor, String> BLOOMS = Map.of(
            CardColor.RED, "bloom_red", CardColor.YELLOW, "bloom_yellow",
            CardColor.BLUE, "bloom_blue", CardColor.GREEN, "bloom_green");
    private static final Set<String> PUBLIC = Set.of("place", "draw", "shield",
            "ratchet", "lock_zero", "lock_two", "lock_four", "lock_eight",
            "cloud", "charge", "fizzle", "thunder", "thunder_short",
            "whip", "slam", "tap", "deal", "stack", "catch", "recycle", "reverse", "stamp", "bloom", "swirl",
            "tension", "thud", "clasp", "compress", "rebound", "vault", "snap");
    private static final Map<String, Integer> requests = new ConcurrentHashMap<>();
    private static final Map<String, Integer> started = new ConcurrentHashMap<>();
    private static volatile String invalid;
    // 开局发牌可能在驱动看到首份快照的同一刻先发声。首局从监听器注册时开始收集。
    private static volatile boolean flight = FLIGHT;

    private FeelSounds() {}

    @SubscribeEvent
    public static void request(PlaySoundEvent event) {
        if (event.getSound() != null && listening(event.getSound())) record(event.getSound(), requests);
    }

    @SubscribeEvent
    public static void source(PlaySoundSourceEvent event) {
        if (listening(event.getSound())) record(event.getSound(), started);
    }

    private static boolean listening(SoundInstance sound) {
        // 持云快照可在客户端驱动认出新一局前启动风声。请求与音频线程起音必须在同一窗口计数。
        return flight || FEEL && FeelClient.running()
                || (STORM || PENALTY) && sound.getLocation().getPath().equals(PREFIX + "storm_wind");
    }

    private static void reset() {
        requests.clear();
        started.clear();
        invalid = null;
    }

    static void beginFlight(FlightCase example) {
        if (example == FlightCase.OPENING) return;
        if (!STORM && !PENALTY) reset();
        flight = true;
    }

    static void verifyFlight(FlightCase example) {
        flight = false;
        LOG.info("[GF3] AUDIO {} {} requests={} started={}", ROLE, example, requests, started);
        if (invalid != null) throw new IllegalStateException("Wrong route " + invalid);
        if (example.drawCount() > 0) {
            once("draw");
            if (example == FlightCase.PENALTY12) {
                if (!requests.containsKey("stack")) throw new IllegalStateException("Missing large penalty sounds");
                once("catch");
            }
            return;
        }
        once("slam");
        if (example == FlightCase.OPENING) {
            int deals = requests.getOrDefault("deal", 0);
            if (deals < 1 || deals > 14 || deals != started.getOrDefault("deal", 0)) {
                throw new IllegalStateException("Opening requests and actual sources differ");
            }
            return;
        }
        once("whip");
        // 降帧允许合并经过的轻落点，但不能补响，末张始终只有一次重拍。
        int taps = requests.getOrDefault("tap", 0);
        if (example.order().size() > 1 && taps == 0 || taps >= example.order().size()) {
            throw new IllegalStateException("Wrong number of light landings " + taps);
        }
    }

    private static void once(String sound) {
        if (requests.getOrDefault(sound, 0) != 1) throw new IllegalStateException("Expected one " + sound);
    }

    static void verifyEffect(EffectCase example) {
        flight = false;
        LOG.info("[GF4] AUDIO {} {} requests={} started={}", ROLE, example, requests, started);
        if (invalid != null) throw new IllegalStateException("Wrong route " + invalid);
        heard("whip", example.extra == 0);
        heard("swirl", example.extra > 0);
        heard("slam", true);
        heard("reverse", example == EffectCase.REVERSE);
        heard("stamp", example == EffectCase.SKIP);
        verifyBloom(example.choice() ? example.color : CardColor.NONE);
        heard("turn", ROLE.equals("a") && example == EffectCase.SKIP
                || ROLE.equals("b") && !example.winning() && example != EffectCase.REVERSE
                && example != EffectCase.SKIP && example != EffectCase.DRAW_FOUR);
        int petals = ROLE.equals("a") && example.choice() ? example == EffectCase.CHANGE ? 2 : 1 : 0;
        if (requests.getOrDefault("petal", 0) != petals || started.getOrDefault("petal", 0) != petals) {
            throw new IllegalStateException("Wrong local petal count");
        }
    }

    private static void heard(String key, boolean expected) {
        heard(key, expected ? 1 : 0);
    }

    private static void verifyBloom(CardColor color) {
        heard("bloom", false);
        BLOOMS.forEach((candidate, cue) -> heard(cue, candidate == color));
    }

    private static boolean isPublic(String cue) {
        return PUBLIC.contains(cue) || BLOOMS.containsValue(cue);
    }

    private static void heard(String key, int count) {
        if (requests.getOrDefault(key, 0) != count || started.getOrDefault(key, 0) != count) {
            throw new IllegalStateException("Expected " + count + " requests and sources for " + key);
        }
    }

    static void verifyPenalty(PenaltyCase example) {
        flight = false;
        LOG.info("[GF5] AUDIO {} {} requests={} started={}", ROLE, example, requests, started);
        if (invalid != null) throw new IllegalStateException("Wrong route " + invalid);
        int reflections = example == PenaltyCase.REFLECT_TWICE ? 2 : example == PenaltyCase.REFLECT_AUTO ? 1 : 0;
        int plays = example.accept() ? 0 : example == PenaltyCase.REFLECT_TWICE ? 2 : 1;
        heard("whip", plays);
        heard("slam", plays);
        heard("tension", example.launch());
        heard("thud", example == PenaltyCase.RECOLOR || example == PenaltyCase.EIGHT || example == PenaltyCase.TEN);
        heard("clasp", example == PenaltyCase.MAX);
        heard("compress", reflections);
        heard("rebound", reflections);
        heard("vault", example == PenaltyCase.PASS);
        heard("snap", example.snap());
        heard("draw", example.draw() > 0);
        heard("catch", example.draw() > 0);
        heard("thunder", example == PenaltyCase.SODA);
        heard("petal", ROLE.equals("a") && example.choice());
        verifyBloom(example.choice() ? CardColor.YELLOW : CardColor.NONE);
        heard("reverse", false);
        heard("stamp", false);
        heard("storm_wind", example == PenaltyCase.SODA && !ROLE.equals("c"));
        reset();
    }

    static void verifyStorm(WheelCase example) {
        flight = false;
        LOG.info("[GF6] AUDIO {} {} requests={} started={}", ROLE, example, requests, started);
        if (invalid != null) throw new IllegalStateException("Wrong route " + invalid);
        int steps = requests.getOrDefault("ratchet", 0);
        // 掉帧允许越过多格，只比较实际响起的次数，不假设每个客户端始终满帧。
        if (steps > WheelMotion.MAX_STEPS || (steps > 0) != example.wheel()) throw new IllegalStateException("Wrong ratchet " + steps);
        heard("ratchet", steps);
        heard("lock_zero", example.wheel() && example.first == 0);
        heard("lock_two", example.first == 2);
        heard("lock_four", example.first == 4);
        heard("lock_eight", example.first == 8);
        heard("storm_wind", example.power > 0 && !ROLE.equals("c"));
        heard("cloud", example.power > 0);
        heard("charge", example.power > 0);
        heard("fizzle", example.power > 0 && example.second == 0);
        heard("thunder", example.second > 0 && example != WheelCase.DOUBLE);
        heard("thunder_short", example == WheelCase.DOUBLE);
        heard("tension", example == WheelCase.COMBO);
        int batches = (example.first > 0 ? 1 : 0) + (example.second > 0 ? 1 : 0);
        heard("draw", batches);
        heard("catch", batches);
        heard("recycle", example == WheelCase.DOUBLE);
        reset();
    }

    static void verifyCrown(CrownCase example) {
        flight = false;
        LOG.info("[GF7] AUDIO {} {} requests={} started={}", ROLE, example, requests, started);
        if (invalid != null) throw new IllegalStateException("Wrong route " + invalid);
        boolean player = !ROLE.equals("c");
        boolean winner = ROLE.equals(example.winnerChair() == 3 ? "a" : "b");
        heard("announce", player && example.twoAnnouncements() ? 2 : 0);
        heard("slam", example.twoAnnouncements() ? 3 : 1);
        heard("win", winner);
        heard("finish", player && !winner);
        heard("draw", example == CrownCase.REFILL);
        heard("catch", example == CrownCase.REFILL);
        heard("swirl", example == CrownCase.CLEAR);
        verifyBloom(CardColor.NONE);
        for (String key : Set.of("end", "reverse", "compress", "rebound", "ratchet", "cloud", "charge")) {
            heard(key, false);
        }
    }

    static void verifyWheel(int cards) {
        flight = false;
        if (cards == 5) return; // 末手直接结算
        LOG.info("[GF3] WHEEL {} cards={} requests={} started={}", ROLE, cards, requests, started);
        int batches = cards == 21 ? 2 : 1;
        if (invalid != null || !requests.containsKey("deal") || requests.getOrDefault("catch", 0) != batches
                || requests.getOrDefault("recycle", 0) != batches - 1) throw new IllegalStateException("Wrong penalty audio");
    }

    private static void record(SoundInstance sound, Map<String, Integer> counts) {
        var id = sound.getLocation();
        if (!id.getNamespace().equals(GamePlat.MOD_ID) || !id.getPath().startsWith(PREFIX)) return;
        String cue = id.getPath().substring(PREFIX.length());
        int count = counts.merge(cue, 1, Integer::sum);
        // 同帧起音也允许，但不能等到落桌后才补响这次出牌的甩风。
        if (PENALTY && counts == started && cue.equals("slam") && started.getOrDefault("whip", 0) < count) {
            invalid = "slam before whip";
        }
        if (isPublic(cue)) {
            if (sound.getSource() != SoundSource.BLOCKS || sound.isRelative()
                    || sound.getAttenuation() != SoundInstance.Attenuation.LINEAR
                    || CENTER.distToCenterSqr(sound.getX(), sound.getY(), sound.getZ()) > .01) invalid = cue;
        } else {
            // B 只允许自己的提示、合法手牌悬停与全桌报单，C 全程没有玩家通道。
            if (sound.getSource() != SoundSource.PLAYERS || !sound.isRelative()
                    || sound.getAttenuation() != SoundInstance.Attenuation.NONE
                    || ROLE.equals("c") || ROLE.equals("b") && !cue.equals("settle") && !cue.equals("turn")
                    && !cue.equals("storm_wind")
                    && !ownStormHover(cue, counts)
                    && !(FLIGHT && cue.equals("announce")) && !(EFFECTS && cue.equals("finish"))
                    && !(CROWN && Set.of("announce", "finish", "win").contains(cue))
                    && !((EFFECTS || PENALTY || STORM) && cue.equals("respond"))) {
                invalid = cue;
            }
        }
    }

    private static boolean ownStormHover(String cue, Map<String, Integer> counts) {
        // 新开放的手牌可能连续移过鼠标，GestureSounds 将第二次悬停合并为快速划牌声。
        if (!STORM || !(cue.equals("hover") || cue.equals("riffle"))) return false;
        if (cue.equals("riffle") && !requests.containsKey("hover")) return false;
        // 音频线程只核对已经在本人决策期内验证过的请求。
        if (counts == started) return started.getOrDefault(cue, 0) <= requests.getOrDefault(cue, 0);
        return ClientColorCards.current().flatMap(view -> view.personal()).flatMap(p -> p.decision()).isPresent();
    }

    static void verify() {
        LOG.info("[GF2] AUDIO {} requests={} started={}", ROLE, requests, started);
        if (invalid != null || requests.keySet().stream().noneMatch(FeelSounds::isPublic)) {
            throw new IllegalStateException("Wrong sound route " + ROLE + " " + invalid);
        }
        if (ROLE.equals("a")) {
            if (!requests.keySet().containsAll(Set.of("hover", "deselect", "invalid", "press"))
                    || requests.getOrDefault("select", 0) != 2 || requests.getOrDefault("warning", 0) != 1) {
                throw new IllegalStateException("Missing or repeated gesture or warning");
            }
        }
        if (ROLE.equals("b") && requests.getOrDefault("turn", 0) != 1) {
            throw new IllegalStateException("Missing or repeated new turn");
        }
    }
}
