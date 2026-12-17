package dev.gameplat.engine.games.colorcards.card;

public enum CardColor {
    RED("red"), YELLOW("yellow"), BLUE("blue"), GREEN("green"), NONE("none");

    final String key;

    CardColor(String key) {
        this.key = key;
    }
}
