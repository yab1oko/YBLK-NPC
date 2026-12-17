package com.ksorgh.yblknpc.action;

/** Comparison operators of conditions. */
public enum Compare {
    AT_LEAST(">="), MORE(">"), EQUAL("=="), NOT_EQUAL("!="), LESS("<"), AT_MOST("<=");

    private final String id;

    Compare(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public boolean test(double left, double right) {
        return switch (this) {
            case AT_LEAST -> left >= right;
            case MORE -> left > right;
            case EQUAL -> Math.abs(left - right) < 1e-9;
            case NOT_EQUAL -> Math.abs(left - right) >= 1e-9;
            case LESS -> left < right;
            case AT_MOST -> left <= right;
        };
    }

    public static Compare byId(String id) {
        for (Compare compare : values()) {
            if (compare.id.equals(id)) {
                return compare;
            }
        }
        return AT_LEAST;
    }
}
