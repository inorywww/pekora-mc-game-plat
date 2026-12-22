package dev.gameplat.devpair;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.colorcards.card.CardFaceRenderer;
import dev.gameplat.common.client.colorcards.card.HandTray;
import dev.gameplat.common.client.colorcards.hand.CardHandLayout;
import dev.gameplat.engine.games.colorcards.card.Card;
import dev.gameplat.engine.games.colorcards.card.StandardDeck;
import dev.gameplat.forge.GamePlat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** 双客户端专用的本地样牌，不接收牌局数据或发送操作。 */
@Mod.EventBusSubscriber(modid = GamePlat.MOD_ID, value = Dist.CLIENT)
public final class HandSampleScreen extends Screen {
    private static final Set<String> SAMPLES = Set.of("red/6/1", "yellow/9/1", "green/5/1", "blue/draw_two/1",
            "red/reverse/1", "none/wild/1", "none/lightning/1", "none/shield/1");
    private final List<Card> cards;
    private final Set<String> ids;
    private final List<String> selected = new ArrayList<>();
    private CardHandLayout layout;

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        var command = Commands.literal("pekora_sample").executes(ctx -> open(8));
        for (int count : List.of(8, 36, 60)) {
            command.then(Commands.literal(Integer.toString(count)).executes(ctx -> open(count)));
        }
        event.getDispatcher().register(command);
    }

    private static int open(int count) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        // 回车后聊天界面会主动关闭，排队等它关完再打开预览。
        mc.tell(() -> {
            if (player == null || player != mc.player || !player.isAlive()) return;
            if (ClientColorCards.hasActiveMatch()) {
                player.displayClientMessage(Component.literal("请结束对局后再预览样牌"), true);
            } else if (mc.screen == null && mc.getOverlay() == null) {
                mc.setScreen(new HandSampleScreen(count));
            }
        });
        return 1;
    }

    private HandSampleScreen(int count) {
        super(Component.literal("四色牌样稿"));
        // 每种基础牌面只取一张，默认八张与首次试玩保持一致，最多查看全部 60 种。
        cards = StandardDeck.cards().stream().filter(c -> c.copy() == 1)
                .sorted(Comparator.comparing(c -> !SAMPLES.contains(c.id()))).limit(count).toList();
        ids = cards.stream().map(Card::id).collect(Collectors.toSet());
    }

    @Override
    protected void init() {
        arrange(layout == null ? 0 : layout.pages().page());
    }

    private void arrange(int page) {
        var order = new HashMap<String, Integer>();
        for (int i = 0; i < selected.size(); i++) order.put(selected.get(i), i + 1);
        layout = CardHandLayout.compute(width, height, cards, order, ids, page);
    }

    @Override
    public void tick() {
        if (ClientColorCards.hasActiveMatch()) onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        HandTray.draw(g, layout);
        var pages = layout.pages();
        String hint = "本地样牌 · " + cards.size() + " 张 · 点击选牌 · ESC 关闭";
        if (pages.count() > 1) {
            hint += " · " + (pages.page() + 1) + "/" + pages.count() + " 页";
            int y = (layout.baseY() + height - CardHandLayout.BOTTOM_MARGIN - font.lineHeight) / 2;
            if (pages.page() > 0) g.drawCenteredString(font, "<", layout.viewportLeft() / 2, y, 0xFFFFD85E);
            if (pages.page() + 1 < pages.count()) {
                g.drawCenteredString(font, ">", (layout.viewportRight() + width) / 2, y, 0xFFFFD85E);
            }
        }
        g.drawCenteredString(font, hint, width / 2, 8, 0xFFFFF1D8);
        var hover = layout.hitTest(mouseX, mouseY).orElse(null);
        for (var slot : layout.slots()) {
            CardFaceRenderer.drawCard(g, font, slot.card(), slot.x(), slot.y(), slot.width(), slot.height(),
                    slot.interactive(), slot.selected(), selected.size() > 1 ? slot.orderNumber() : 0, slot == hover);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return false;
        layout.hitTest(x, y).ifPresent(slot -> {
            String id = slot.card().id();
            if (!selected.remove(id)) selected.add(id);
        });
        arrange(layout.pageAt(x, y));
        return true;
    }
}
