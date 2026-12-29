package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.client.room.RoomPanelScreen;
import dev.gameplat.common.client.texasholdem.HoldemClient;
import dev.gameplat.common.game.texasholdem.network.HoldemAction;
import dev.gameplat.common.game.texasholdem.network.HoldemRequest;
import dev.gameplat.common.game.texasholdem.network.HoldemState;
import dev.gameplat.common.network.RoomView;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.HoldemNetwork;
import dev.gameplat.forge.network.RoomNetwork;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.File;

import static dev.gameplat.devpair.trio.HoldemChecks.check;
import static dev.gameplat.devpair.trio.TrioRun.*;
import static dev.gameplat.engine.games.texasholdem.betting.BetDecision.Action.*;

/** 两端分别从正式同步缓存取样，各自发送操作。重启点只在进程启动时判断一次。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class RecoveryClient {
    static final boolean ENABLED = RecoveryViews.ENABLED;
    static final int STEP = !ENABLED ? -1 : has("saved-2") ? 2 : has("saved-1") ? 1 : 0;
    private static final boolean A = ROLE.equals("a");
    private static final File AUDIO = new File("actual" + STEP + ".wav");
    private static int delay, think, managed, paused, ready, readyHand, score, fresh, reveal, result;
    private static int partial;
    private static long token;
    private static boolean closed;

    static boolean stopping() {
        return ENABLED && has("saved-" + (STEP + 1));
    }

    @SubscribeEvent
    public static void sound(PlaySoundSourceEvent event) {
        var sound = event.getSound();
        if (ENABLED && sound != null && sound.getLocation().getNamespace().equals(GamePlat.MOD_ID)) {
            LogUtils.getLogger().info("[G5C] SOUND side={} cue={} category={} local={} bytes={}",
                    ROLE, sound.getLocation().getPath(), sound.getSource(), sound.isRelative(), AUDIO.length());
        }
    }

    static void tick(Minecraft mc) {
        var s = HoldemClient.current().orElse(null);
        var board = HoldemClient.publicAt(mc.level.dimension().location(), CENTER).orElse(null);
        RecoveryViews.sample(ROLE, s, board);
        if (s == null) {
            room(mc);
            return;
        }
        var v = s.view();
        if (s.paused()) {
            if (++paused == 12) image(mc, "alone");
            return;
        }
        if (closed && !s.roundId().toString().equals(read("round"))) {
            check(v.handNumber() == 1 && v.board().isEmpty() && v.showdown().isEmpty() && v.pot() == 30
                    && v.seats().stream().allMatch(row -> row.invested() + row.balance() == 1000)
                    && s.motion().actions().stream().allMatch(e -> e.kind() == HoldemAction.Kind.SMALL_BLIND
                    || e.kind() == HoldemAction.Kind.BIG_BLIND), "new match residue");
            if (s.actor() >= 0 && ++fresh == 18) {
                image(mc, "fresh");
                mark("fresh-" + ROLE, true);
            }
            return;
        }
        if (v.handNumber() == 1 && has("dropped") && !has("returned")) {
            if (A && !s.drivers().managed().isEmpty() && s.motion().actions().stream()
                    .anyMatch(e -> e.source() == HoldemAction.Source.MANAGED) && ++managed == 10) {
                image(mc, "managed");
                mark("managed-a", true);
            }
            return;
        }
        if (v.handNumber() == 2 && !has("resumed")) return;
        if (v.score().isPresent()) {
            if (!closed && ++score == 32) image(mc, "score");
            if (!closed && score >= 52 && (A || has("room-a"))) {
                HoldemClicks.settlement(mc);
                closed = true;
            }
        } else if (v.result().isPresent()) {
            if (v.handNumber() == 4 && ++result == 20) image(mc, "result");
            if (s.ready().total() == 2) prepare(mc, s);
        } else if (!v.showdown().isEmpty()) {
            if (++reveal == 16) image(mc, "showdown");
            if (v.board().size() == 3) image(mc, "flop");
        } else if (s.decision().isPresent()) {
            decide(mc, s);
        }
    }

    private static void room(Minecraft mc) {
        var room = ClientRoom.current().orElse(null);
        if (room == null || !(mc.screen instanceof RoomPanelScreen) || !has("seated-" + STEP)) return;
        if (closed && !has("room-" + ROLE)) mark("room-" + ROLE, true);
        if (has("round") && (!closed || !has("room-a") || !has("room-b"))) return;
        if (room.members().size() != 2 || --delay > 0) return;
        if (room.action() == RoomView.Action.READY || room.action() == RoomView.Action.START) RoomNetwork.sendAction(room);
        delay = 10;
    }

    private static void decide(Minecraft mc, HoldemState s) {
        if (token != s.token()) {
            think = 0;
            token = s.token();
        }
        if (++think != 22) return;
        int hand = s.view().handNumber();
        image(mc, "decision-" + hand);
        if (!A && hand == 1 && !has("dropped")) {
            HoldemCompanionClient.disconnect(mc, s.self());
            return;
        }
        var d = s.decision().orElseThrow();
        var action = hand == 3 ? FOLD : hand == 4 && d.actions().contains(ALL_IN) ? ALL_IN
                : d.actions().contains(CHECK) ? CHECK : CALL;
        check(d.actions().contains(action), "decision " + d);
        HoldemNetwork.send(HoldemRequest.bet(s, action, action == ALL_IN ? d.amounts().allInTo() : 0));
    }

    private static void prepare(Minecraft mc, HoldemState s) {
        int hand = s.view().handNumber();
        if (readyHand != hand) {
            ready = partial = 0;
            readyHand = hand;
        }
        boolean firstReady = s.ready().count() == 1;
        if (firstReady && ++partial == 12) image(mc, "partial-" + hand);
        // 第二把只准备 A，等服务器走完阅读计时。其余两把 B 必须先收到 A 的准备状态。
        if (A && !firstReady && ++ready == 16 || !A && hand != 2 && firstReady && partial == 24) {
            LogUtils.getLogger().info("[G5C] READY side={} hand={}", ROLE, hand);
            HoldemNetwork.send(HoldemRequest.ready(s));
        }
    }

    private static void image(Minecraft mc, String name) {
        HoldemUi.image(mc, "step-" + STEP + "-" + name);
    }
}
