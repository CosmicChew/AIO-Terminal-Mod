package com.cosmicchew.terminalmod.menu;

public enum TerminalHeight {
    SMALL("Small", 4, 256),
    MEDIUM("Medium", 6, 292),
    LARGE("Large", 8, 328);

    private final String label;
    private final int rows;
    private final int screenHeight;

    TerminalHeight(String label, int rows, int screenHeight) {
        this.label = label;
        this.rows = rows;
        this.screenHeight = screenHeight;
    }

    public String getLabel() {
        return label;
    }

    public int getRows() {
        return rows;
    }

    public int getScreenHeight() {
        return screenHeight;
    }

    public TerminalHeight next() {
        return switch (this) {
            case SMALL -> MEDIUM;
            case MEDIUM -> LARGE;
            case LARGE -> SMALL;
        };
    }

    public static TerminalHeight fromOrdinal(int ord) {
        TerminalHeight[] vals = values();
        if (ord < 0 || ord >= vals.length) return SMALL;
        return vals[ord];
    }
}
