package dev.gameplat.common.client.input;

public enum EscapeAction {
    CANCEL_MANAGE, CLOSE_VIEW, CLEAR_SELECTION, FOLD_DECISION, OPEN_MENU;

    public static EscapeAction resolve(boolean managementOpen, boolean dismissible, boolean selected, boolean deciding) {
        if (managementOpen) return CANCEL_MANAGE;
        if (dismissible) return CLOSE_VIEW;
        if (selected) return CLEAR_SELECTION;
        return deciding ? FOLD_DECISION : OPEN_MENU;
    }
}
