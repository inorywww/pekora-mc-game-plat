package dev.gameplat.devpair.trio;

import com.mojang.logging.LogUtils;
import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout;
import dev.gameplat.common.game.colorcards.network.update.CardDelivery;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import dev.gameplat.forge.GamePlat;
import dev.gameplat.forge.network.TrioCardProbe;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.gameplat.devpair.trio.TrioRun.*;

/** 只对 Feel 首局生效。鼠标坐标只传给实际牌局画面，不移动系统指针。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class FeelClient {
    private enum Step { REST, HOVER, SELECTED, DESELECTED, BAD_CARD, INVALID, WHEEL, SELECT_WHEEL, BUTTON, SUBMIT, SENT }
    private static final Logger LOG = LogUtils.getLogger();
    private static final String WHEEL = "none/wheel/1";
    private static UUID round;
    private static volatile boolean running;
    private static Step step = Step.REST;
    private static int x, y, receipts;
    private static long renderedAt;
    private static boolean badReply;

    private FeelClient() {}

    static boolean running() { return running; }

    static void begin(UUID first) {
        if (round != null) return;
        round = first;
        running = true;
        if (ROLE.equals("a")) TrioCardProbe.install(FeelClient::receive);
    }

    private static void receive(CardDelivery delivery) {
        if (!running || delivery.attempt() == 0) return;
        receipts++;
        var before = ClientColorCards.current().orElseThrow();
        var after = delivery.update().snapshot().orElse(null);
        // 探针在正式客户端应用回执前运行。手牌必须仍在，实际回执只移走刚提交的那张。
        badReply |= step != Step.SENT || delivery.result() != CardDelivery.Result.ACCEPTED
                || !ClientColorCards.alreadySubmitted(before) || !ClientColorCards.playLaunch().charging(WHEEL)
                || after == null || !round.equals(after.roundId())
                || !before.personal().orElseThrow().hand().stream().filter(c -> !c.id().equals(WHEEL)).toList()
                    .equals(after.personal().orElseThrow().hand());
        LOG.info("[GF2] reply {} attempt={} before={} after={}", delivery.result(), delivery.attempt(),
                before.personal().orElseThrow().hand().size(), after == null ? -1 : after.personal().orElseThrow().hand().size());
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Pre event) {
        if (!running || !(event.getScreen() instanceof ColorCardsScreen screen)) return;
        var mc = Minecraft.getInstance();
        if (!mc.isWindowActive() || mc.getOverlay() != null || step == Step.SENT) return;
        var view = ClientColorCards.current().filter(v -> v.roundId().equals(round)).orElse(null);
        if (view == null) return;
        // 用正式布局、绘制和命中逻辑，仅替换当前帧的指针输入。B 的指针留在空白处。
        event.setCanceled(true);
        if (renderedAt == 0) {
            aim(screen, view);
            screen.mouseMoved(x, y);
            renderedAt = Util.getMillis();
        }
        if (step == Step.SUBMIT) {
            click(screen);
            click(screen);
            if (!ClientColorCards.alreadySubmitted(view) || !ClientColorCards.playLaunch().charging(WHEEL)
                    || ClientColorCards.current().orElseThrow() != view
                    || view.personal().orElseThrow().hand().size() != 5) {
                throw new IllegalStateException("Play changed hand before receipt or did not lock");
            }
            step = Step.SENT;
        }
        screen.renderWithTooltip(event.getGuiGraphics(), x, y, event.getPartialTick());
        if (step == Step.SENT) {
            // 网络回执在主线程排队，必须在本帧结束前保留等待态，避免依赖局域网往返时长。
            event.getGuiGraphics().flush();
            grab(mc, "PENDING");
        }
    }

    private static void aim(ColorCardsScreen screen, ColorCardsSnapshot view) {
        if (step == Step.REST) {
            x = y = -1;
            return;
        }
        var hand = view.personal().orElseThrow().hand();
        var layout = CardHandLayout.compute(screen.width, screen.height, hand, Map.of(), Set.of(), 0);
        if (step == Step.BUTTON || step == Step.SUBMIT) {
            var selection = new HandSelection();
            selection.toggle(view, hand.stream().filter(c -> c.id().equals(WHEEL)).findFirst().orElseThrow());
            var button = ColorCardsUiLayout.actionButtons(screen.width, layout.baseY(), view, selection.evaluate(view))
                    .stream().filter(b -> b.kind() == ColorCardsUiLayout.ButtonKind.CONFIRM_PLAY && b.enabled())
                    .findFirst().orElseThrow();
            x = button.x() + button.width() / 2;
            y = button.y() + button.height() / 2;
            return;
        }
        String id = switch (step) {
            case BAD_CARD, INVALID -> "blue/5/1";
            case WHEEL, SELECT_WHEEL -> WHEEL;
            default -> "red/3/1";
        };
        var card = layout.slots().stream().filter(s -> s.card().id().equals(id)).findFirst().orElseThrow();
        x = card.x() + card.width() * 2 / 3;
        y = card.y() + card.height() / 2;
    }

    static boolean tick(Minecraft mc, ColorCardsSnapshot view) {
        if (!ROLE.equals("a")) {
            if (!has("feel-selected")) return false;
            if (mc.screen instanceof ColorCardsScreen || ClientColorCards.playLaunch().charging(WHEEL)) {
                throw new IllegalStateException("Unexpected action screen or local charge");
            }
            grab(mc, "WAIT");
            mark("feel-wait-" + ROLE, true);
            return true;
        }
        if (!(mc.screen instanceof ColorCardsScreen screen) || !mc.isWindowActive() || renderedAt == 0) return false;
        long now = Util.getMillis();
        if (now - renderedAt < (step == Step.INVALID ? 85 : 350)) return false;
        if (step == Step.BUTTON && (ClientColorCards.progress(now).orElseThrow().remainingMillis() > 4400
                || !has("feel-wait-b") || !has("feel-wait-c"))) return false;
        grab(mc, step.name());
        if (step == Step.HOVER || step == Step.SELECTED || step == Step.BAD_CARD || step == Step.WHEEL) {
            long before = screen.lastLeftClick();
            click(screen);
            if (screen.lastLeftClick() == before || ClientColorCards.alreadySubmitted(view)) {
                throw new IllegalStateException("Missed or prematurely submitted " + step);
            }
        }
        if (step == Step.SELECT_WHEEL) mark("feel-selected", true);
        step = Step.values()[step.ordinal() + 1];
        renderedAt = 0;
        return step == Step.SUBMIT;
    }

    private static void click(ColorCardsScreen screen) {
        screen.mouseClicked(x, y, 0);
        screen.mouseReleased(x, y, 0);
    }

    private static void grab(Minecraft mc, String label) {
        String name = "GF2_" + label + ".png";
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> LOG.info("[GF2] FRAME {} {}", ROLE, name));
    }

    static void verify() {
        running = false;
        if (ROLE.equals("a") && (step != Step.SENT || receipts != 1 || badReply || ClientColorCards.playLaunch().charging(WHEEL))) {
            throw new IllegalStateException("Expected exactly one accepted wheel and one departure");
        }
        FeelSounds.verify();
        LOG.info("[GF2] PASS {} round={} receipts={}", ROLE, round, receipts);
    }
}
