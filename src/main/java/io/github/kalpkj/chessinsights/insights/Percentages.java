package io.github.kalpkj.chessinsights.insights;

/**
 * Whole-number percentages that always add up to exactly 100.
 *
 * Rounding each share on its own can miss: a third each rounds to
 * 33 + 33 + 33 = 99. The largest remainder method rounds every share down,
 * then gives the points still missing, one each, to the shares that lost the
 * most by rounding down. On a tie the earlier share wins the point.
 */
final class Percentages {

    private Percentages() {
    }

    static int[] of(int... counts) {
        int total = 0;
        for (int count : counts) {
            total += count;
        }
        int[] percentages = new int[counts.length];
        long[] remainders = new long[counts.length];
        int given = 0;
        for (int i = 0; i < counts.length; i++) {
            // Whole-number arithmetic: exact, so remainders compare exactly.
            percentages[i] = counts[i] * 100 / total;
            remainders[i] = counts[i] * 100L % total;
            given += percentages[i];
        }
        for (int missing = 100 - given; missing > 0; missing--) {
            int largest = 0;
            for (int i = 1; i < counts.length; i++) {
                if (remainders[i] > remainders[largest]) {
                    largest = i;
                }
            }
            percentages[largest]++;
            remainders[largest] = -1; // one spare point per share at most
        }
        return percentages;
    }
}
