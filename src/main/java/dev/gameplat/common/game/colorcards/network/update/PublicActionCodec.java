package dev.gameplat.common.game.colorcards.network.update;

import dev.gameplat.common.game.colorcards.view.ColorCardsTabletop;
import dev.gameplat.engine.games.colorcards.event.PublicAction;
import dev.gameplat.engine.games.colorcards.event.PublicAction.*;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

import static dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.MAX_ACTIONS;
import static dev.gameplat.common.game.colorcards.view.ColorCardsTabletop.MAX_EVENTS;

/** 一个桌面包内按请求分组，保留自动推进事件的原始顺序。 */
final class PublicActionCodec {
    private PublicActionCodec() {}

    static void validate(ColorCardsTabletop view, List<PublicAction> actions) {
        if (actions.size() > MAX_ACTIONS) throw new IllegalArgumentException("Too many actions");
        int remaining = MAX_EVENTS;
        boolean ended = false;
        for (var action : actions) {
            int size = action.events().size();
            if (size == 0 || size > remaining) throw new IllegalArgumentException("Invalid action size");
            remaining -= size;
            for (var event : action.events()) {
                if (ended) throw new IllegalArgumentException("Events after settlement");
                if (event instanceof RoundEnded) {
                    if (view.phase() != ColorCardsTabletop.Phase.SETTLED) {
                        throw new IllegalArgumentException("Settlement without final snapshot");
                    }
                    ended = true;
                }
            }
        }
    }

    static void write(FriendlyByteBuf out, ColorCardsTabletop view, List<PublicAction> actions) {
        out.writeByte(actions.size());
        if (actions.isEmpty()) return;
        var codec = new PublicEventCodec(out, view.hands());
        for (var action : actions) {
            out.writeShort(action.events().size());
            for (var event : action.events()) codec.write(event);
        }
    }

    static List<PublicAction> read(FriendlyByteBuf in, ColorCardsTabletop view) {
        int count = in.readUnsignedByte();
        if (count > MAX_ACTIONS) throw new IllegalArgumentException("Invalid action count");
        if (count == 0) return List.of();
        var codec = new PublicEventCodec(in, view.hands());
        var actions = new ArrayList<PublicAction>(count);
        int remaining = MAX_EVENTS;
        for (int i = 0; i < count; i++) {
            int size = in.readUnsignedShort();
            if (size < 1 || size > remaining) throw new IllegalArgumentException("Invalid action size");
            remaining -= size;
            var events = new ArrayList<Event>(size);
            for (int j = 0; j < size; j++) events.add(codec.read());
            actions.add(new PublicAction(events));
        }
        return actions;
    }
}
