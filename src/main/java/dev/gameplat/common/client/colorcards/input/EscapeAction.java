package dev.gameplat.common.client.colorcards.input;

public enum EscapeAction {
    CANCEL_MANAGE, CLOSE_SETTLEMENT, CLEAR_SELECTION, FOLD_DECISION, OPEN_MENU;

    public static EscapeAction resolve(boolean managementOpen, boolean settled, boolean selected, boolean deciding) {
        if (managementOpen) return CANCEL_MANAGE;
        if (settled) return CLOSE_SETTLEMENT;
        if (selected) return CLEAR_SELECTION;
        return deciding ? FOLD_DECISION : OPEN_MENU;
    }
}
