package dev.lussuria.region.model;

public enum FlagState {
    EVERYONE,
    WHITELIST,
    NONE;

    public static FlagState fromInput(String input) {
        for (FlagState state : values()) {
            if (state.name().equalsIgnoreCase(input)) {
                return state;
            }
        }
        return null;
    }

    public String displayName() {
        return name().toLowerCase();
    }
}
