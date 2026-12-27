package dev.gameplat.devpair.trio.flight;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.common.client.colorcards.hand.HandSelection;
import dev.gameplat.common.client.colorcards.screen.ColorCardsScreen;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout;
import dev.gameplat.common.client.colorcards.screen.ColorCardsUiLayout.ButtonKind;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ScreenEvent;

import java.util.List;

/** 只计算模拟指针的目标。真实选牌、命中、操作和提交锁均由 ColorCardsScreen 处理。 */
public final class FlightInput {
    private final List<String> order;
    private final ButtonKind action;
    private final HandSelection planned = new HandSelection();
    private int selected, x, y;
    private long presented;
    private boolean sent;

    public FlightInput(FlightCase example) {
        order = example.order();
        action = switch (example) {
            case DRAW -> ButtonKind.DRAW;
            case PENALTY12 -> ButtonKind.ACCEPT_PENALTY;
            default -> ButtonKind.CONFIRM_PLAY;
        };
    }

    public FlightInput(String card) {
        order = List.of(card);
        action = ButtonKind.CONFIRM_PLAY;
    }

    public void render(ScreenEvent.Render.Pre event, ColorCardsScreen screen, ColorCardsSnapshot view) {
        if (sent || view.personal().orElseThrow().decision().isEmpty()) return;
        if (presented == 0) {
            var preview = planned.evaluate(view);
            var hand = view.personal().get().hand();
            var layout = CardHandLayout.compute(screen.width, screen.height, hand, preview.orderMap(),
                    preview.interactiveIds(), 0);
            if (selected < order.size()) {
                String id = order.get(selected);
                var slot = layout.slots().stream().filter(s -> s.card().id().equals(id)).findFirst().orElseThrow();
                x = slot.x() + slot.width() / 2;
                y = slot.y() + slot.height() / 2;
                if (!planned.toggle(view, slot.card())) throw new IllegalStateException("Illegal sequence at " + id);
            } else {
                var button = ColorCardsUiLayout.actionButtons(screen.width, layout.baseY(), view, preview)
                        .stream().filter(b -> b.kind() == action && b.enabled()).findFirst().orElseThrow();
                x = button.x() + button.width() / 2;
                y = button.y() + button.height() / 2;
            }
            screen.mouseMoved(x, y);
            presented = Util.getMillis();
        }
        event.setCanceled(true);
        screen.renderWithTooltip(event.getGuiGraphics(), x, y, event.getPartialTick());
    }

    public void tick(Minecraft mc, ColorCardsSnapshot view, Runnable capture) {
        if (sent || presented == 0 || !(mc.screen instanceof ColorCardsScreen screen)
                || !mc.isWindowActive() || mc.getOverlay() != null || Util.getMillis() - presented < 300) return;
        boolean submit = selected == order.size();
        if (submit) capture.run();
        long before = screen.lastLeftClick();
        screen.mouseClicked(x, y, 0);
        screen.mouseReleased(x, y, 0);
        if (before == screen.lastLeftClick() || ClientColorCards.alreadySubmitted(view) != submit) {
            throw new IllegalStateException("Unexpected click at " + selected + " in " + order + " " + action);
        }
        if (submit) {
            if (!order.stream().allMatch(ClientColorCards.playLaunch()::charging)) {
                throw new IllegalStateException("Missing selected cards");
            }
            sent = true;
        } else {
            selected++;
            presented = 0;
        }
    }
}
