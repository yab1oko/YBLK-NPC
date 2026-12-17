package com.ksorgh.yblknpc.action;

/** How a variable action changes a variable. */
public enum VarOp {
    SET("set"), ADD("add"), SUBTRACT("subtract"), MULTIPLY("multiply");

    private final String id;

    VarOp(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public double apply(double current, double value) {
        return switch (this) {
            case SET -> value;
            case ADD -> current + value;
            case SUBTRACT -> current - value;
            case MULTIPLY -> current * value;
        };
    }

    public static VarOp byId(String id) {
        for (VarOp op : values()) {
            if (op.id.equals(id)) {
                return op;
            }
        }
        return SET;
    }
}
