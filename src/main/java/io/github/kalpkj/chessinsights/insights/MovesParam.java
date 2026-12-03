package io.github.kalpkj.chessinsights.insights;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Reads ?moves= from an address: "e2e4,e7e5" (UCI, comma-separated). Written
 * once for every page that takes a position from the address.
 */
final class MovesParam {

    /** A move in UCI: from-square, to-square, and a promotion piece if any. */
    private static final Pattern UCI = Pattern.compile("[a-h][1-8][a-h][1-8][qrbn]?");

    /** Far longer than any real game: past it, the address is made up. */
    private static final int MAX_MOVES = 600;

    private MovesParam() {
    }

    /** The moves as a list, or empty if any part isn't a move in UCI. */
    static Optional<List<String>> parse(String moves) {
        if (moves.isEmpty()) {
            return Optional.of(List.of());
        }
        List<String> parts = Arrays.asList(moves.split(",", -1));
        boolean valid = parts.size() <= MAX_MOVES && parts.stream().allMatch(part -> UCI.matcher(part).matches());
        return valid ? Optional.of(parts) : Optional.empty();
    }

    /** ?color= : "black", or "white" for anything else. */
    static String color(String color) {
        return "black".equals(color) ? "black" : "white";
    }
}
