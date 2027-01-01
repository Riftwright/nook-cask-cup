package dev.nookcask.machine;

/**
 * A value drawn on its way to where it should stand - a liquid's level, a press's plate, a lever -, so that what the
 * server tells of in one step is seen as a movement. The machine it belongs to keeps it, on the client only (never saved,
 * never sent); asked once a frame, and asked again in the same frame it stands still.
 */
public final class Eased {
    /** Not drawn for so many ticks - out of sight -, it stands at once where it should. */
    private static final double UNSEEN = 20;

    private final double left;
    private double at;
    private double drawn = Double.NEGATIVE_INFINITY;

    /** {@code part}: how much of the way still to go it goes in a tick, 0 to 1. */
    public Eased(double part) {
        this.left = 1 - part;
    }

    /** Where it stands at {@code now}, in game ticks and the part of one, on its way to {@code goal}. */
    public float to(double goal, double now) {
        double since = now - this.drawn;
        if (Math.abs(since) > UNSEEN) {
            this.at = goal;
        } else if (since > 0) {
            this.at += (goal - this.at) * (1 - Math.pow(this.left, since));
        }
        this.drawn = now;
        return (float) this.at;
    }

    /** From 0 to 1, slow at both ends: how far a movement is that is {@code part} over. */
    public static float smooth(double part) {
        double p = Math.clamp(part, 0.0, 1.0);
        return (float) (p * p * (3 - 2 * p));
    }
}
