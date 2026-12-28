package de.highcraft.block;

import net.minecraft.util.StringRepresentable;

/** Piece of a row of sofas or benches, as seen by the person who sits on it: LEFT is the left end. The corners have a second back on that side. */
public enum SeatShape implements StringRepresentable {
    SINGLE("single"), LEFT("left"), RIGHT("right"), MIDDLE("middle"), CORNER_LEFT("corner_left"), CORNER_RIGHT("corner_right");

    private final String name;

    SeatShape(String name) { this.name = name; }

    @Override
    public String getSerializedName() { return name; }
}
