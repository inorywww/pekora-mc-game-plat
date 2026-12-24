package dev.gameplat.common.client.colorcards.input;

public enum EscapeAction {
    CANCEL_MANAGE, CLOSE_SETTLEMENT, CLEAR_SELECTION, OPEN_MENU;

    public static EscapeAction resolve(boolean managementOpen, boolean settled, boolean selected) {
        if (managementOpen) return CANCEL_MANAGE;
        if (settled) return CLOSE_SETTLEMENT;
        return selected ? CLEAR_SELECTION : OPEN_MENU;
    }
}
