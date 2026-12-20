package dev.gameplat.common.client.colorcards.screen;

import dev.gameplat.common.client.ClientColorCards;
import dev.gameplat.common.client.ClientRoom;
import dev.gameplat.common.game.colorcards.view.ColorCardsSnapshot;

import java.util.UUID;

/** 按终局身份决定按钮文案和关闭去向。结算没有 personal，不能用它区分旁观。 */
enum SettlementExit {
    ROOM("gui.pekora_game_plat.color_cards.close_settlement"),
    LEAVE("gui.pekora_game_plat.color_cards.btn_exit_spectating");

    final String label;

    SettlementExit(String label) {
        this.label = label;
    }

    static SettlementExit resolve(ColorCardsSnapshot snapshot, UUID viewer, boolean seated) {
        boolean participant = snapshot.settlement().orElseThrow().entries().stream()
                .anyMatch(entry -> viewer.equals(entry.player()));
        return seated && participant ? ROOM : LEAVE;
    }

    void close(ColorCardsSnapshot snapshot, Runnable stopWatching) {
        ClientColorCards.dismissSettlement();
        if (this == ROOM) {
            ClientRoom.returnToTable(snapshot.tableId());
        } else {
            // 同桌的房间更新可能先到，退出旁观时不能让它再弹出。
            ClientRoom.current().filter(room -> room.tableId().equals(snapshot.tableId()))
                    .ifPresent(room -> ClientRoom.collapse());
            stopWatching.run();
            ClientColorCards.exitSpectating();
        }
    }
}
