package uz.azamat.ustoz;

/** One thing to do. A block step has a block id; an info step only has text. Local: x = right, y = up, z = forward. */
public record Step(int x, int y, int z, String block, String props, String name, String hint) {
    public boolean isBlock() {
        return block != null;
    }

    static Step info(String name, String hint) {
        return new Step(0, 0, 0, null, "", name, hint);
    }

    /** An info step that points at a block. */
    static Step at(int x, int y, int z, String name, String hint) {
        return new Step(x, y, z, null, "at", name, hint);
    }

    boolean points() {
        return isBlock() || props.equals("at");
    }
}
