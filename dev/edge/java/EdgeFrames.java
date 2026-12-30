package com.azhi.mushoku.magic.runtime;

/** Screenshot IO can skip several render ticks. Use the central portion of the crossing for a side view. */
final class EdgeFrames {
    private EdgeFrames() {}

    static String window(double age) {
        if (age < .8 || age >= 9.6) return null;
        if (age < 2.5) return "-early";
        if (age < 3.2) return "-approach";
        if (age < 6.5) return "";
        if (age < 7.8) return "-turn";
        return "-late";
    }

    public static void main(String[] args) {
        // Actual side view from e8be563d, with frames skipped after two PNG writes.
        double[] ages = { .86, 3.38, 6.24, 8.52 };
        for (double age : ages) {
            if ("".equals(window(age))) return;
        }
        throw new AssertionError("No middle frame for recorded edge crossing");
    }
}
