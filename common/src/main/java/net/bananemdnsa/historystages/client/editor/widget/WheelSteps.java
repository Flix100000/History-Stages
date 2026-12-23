package net.bananemdnsa.historystages.client.editor.widget;

/**
 * Turns wheel movement into whole rows or pixels without losing the rest.
 *
 * <p>Minecraft multiplies the wheel by its scroll sensitivity, so below 100 % one notch arrives as
 * a fraction. Cast to int that is zero, and the list never moves however long the player turns.
 * One counter for everything is enough: there is one wheel, and what is left is less than a step.
 */
public final class WheelSteps {

    private static double carry;

    private WheelSteps() {}

    /** Whole steps contained in {@code amount} plus what earlier calls left over. */
    public static int take(double amount) {
        // Turning back starts afresh, or the first notch would only pay off the old remainder.
        if (carry * amount < 0) carry = 0;
        carry += amount;
        // The epsilon keeps ten times 0.1 from counting as nine tenths of a step.
        int whole = (int) (carry + Math.signum(carry) * 1.0e-6);
        carry -= whole;
        return whole;
    }
}
