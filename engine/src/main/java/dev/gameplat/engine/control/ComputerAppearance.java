package dev.gameplat.engine.control;

/** 外观只决定桌边显示。策略、抽牌和结算都不依赖枚举顺序。 */
public enum ComputerAppearance {
    VILLAGER, PIGLIN, ZOMBIE, SKELETON, CAT, WOLF, CREEPER;

    /** 对局公开名使用玩家名不含的空格。只用于显示，身份和权限必须查开局阵容。 */
    public String publicName() {
        return "CPU " + name();
    }
}
