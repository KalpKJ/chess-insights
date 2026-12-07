package io.github.kalpkj.chessinsights.insights;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What the player chose to look at (#27): one time control, one colour, and
 * a range of days. Each one may be off (null). They come from the address
 * (?time=blitz&color=white&from=2026-10-01&to=2026-10-31), so a filtered page
 * can be bookmarked; {@link FiltersArgumentResolver} reads them.
 *
 * @param from the first day included, or null
 * @param to   the last day included, or null
 */
public record Filters(String timeClass, String color, LocalDate from, LocalDate to) {

    public static final Filters NONE = new Filters(null, null, null, null);

    private static final Set<String> TIME_CLASSES = Set.of("bullet", "blitz", "rapid", "daily");
    private static final Set<String> COLORS = Set.of("white", "black");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    /**
     * The SQL that applies the filters to rows of player_games, aliased pg.
     * Each line is "off, or matches": a filter that's off is passed as NULL,
     * and NULL IS NULL is true. Its eight parameters are {@link #sqlArgs}.
     */
    public static final String SQL = """
              AND (CAST(? AS text) IS NULL OR pg.time_class = ?)
              AND (CAST(? AS text) IS NULL OR pg.color = ?)
              AND (CAST(? AS timestamptz) IS NULL OR pg.ended_at >= ?)
              AND (CAST(? AS timestamptz) IS NULL OR pg.ended_at < ?)
            """;

    /**
     * Reads the filters from the address's text. Anything it doesn't know
     * (a misspelt time control, a date that isn't one) is ignored, so a
     * mistyped address still shows a page.
     */
    public static Filters parse(String time, String color, String from, String to) {
        return new Filters(oneOf(time, TIME_CLASSES), oneOf(color, COLORS), day(from), day(to));
    }

    private static String oneOf(String value, Set<String> allowed) {
        if (value == null) {
            return null;
        }
        String lower = value.strip().toLowerCase(Locale.ROOT);
        return allowed.contains(lower) ? lower : null;
    }

    private static LocalDate day(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.strip());  // 2026-10-01
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /**
     * The same filters without the colour: for pages that choose the colour
     * themselves (the tree, the games) or don't depend on it (ratings).
     */
    public Filters withoutColour() {
        return new Filters(timeClass, null, from, to);
    }

    /** The same filters without the days: for leaks, whose saved results aren't kept per day. */
    public Filters withoutDates() {
        return new Filters(timeClass, color, null, null);
    }

    /**
     * A query's parameters in order, with any Object[] among them (such as
     * {@link #sqlArgs}) spread out in its place: join(username, color,
     * filters.sqlArgs(zone), positionId) gives eleven values.
     */
    public static Object[] join(Object... parts) {
        List<Object> all = new ArrayList<>();
        for (Object part : parts) {
            if (part instanceof Object[] many) {
                all.addAll(Arrays.asList(many));
            } else {
                all.add(part);
            }
        }
        return all.toArray();
    }

    /** True if any filter is on. */
    public boolean any() {
        return !equals(NONE);
    }

    /** In words: "Blitz games as White, from 1 October 2026 to 31 October 2026". */
    public String describe() {
        String text = timeClass == null ? "Games" : capitalise(timeClass) + " games";
        if (color != null) {
            text += " as " + capitalise(color);
        }
        if (from != null && to != null) {
            text += ", from " + DAY.format(from) + " to " + DAY.format(to);
        } else if (from != null) {
            text += ", from " + DAY.format(from);
        } else if (to != null) {
            text += ", up to " + DAY.format(to);
        }
        return text;
    }

    /**
     * The eight values for {@link #SQL}, in order. Days become moments where
     * the player is ({@code zone}): "from 1 October" starts at midnight there,
     * and "to 31 October" runs until midnight at the start of 1 November.
     */
    public Object[] sqlArgs(ZoneId zone) {
        OffsetDateTime start = from == null ? null : startOf(from, zone);
        OffsetDateTime end = to == null ? null : startOf(to.plusDays(1), zone);
        return new Object[] {timeClass, timeClass, color, color, start, start, end, end};
    }

    /** The query's own parameters ({@code leading}), then the filters' eight. */
    public Object[] sqlArgsAfter(ZoneId zone, Object... leading) {
        Object[] filterArgs = sqlArgs(zone);
        Object[] args = new Object[leading.length + filterArgs.length];
        System.arraycopy(leading, 0, args, 0, leading.length);
        System.arraycopy(filterArgs, 0, args, leading.length, filterArgs.length);
        return args;
    }

    private static OffsetDateTime startOf(LocalDate day, ZoneId zone) {
        return day.atStartOfDay(zone).toOffsetDateTime().withOffsetSameInstant(ZoneOffset.UTC);
    }

    /** The filters as an address's query: "?time=blitz&color=white", or "" if none. */
    public String query() {
        String params = String.join("&", params());
        return params.isEmpty() ? "" : "?" + params;
    }

    /** The same, to add after other parameters: "&time=blitz&color=white", or "". */
    public String and() {
        String params = String.join("&", params());
        return params.isEmpty() ? "" : "&" + params;
    }

    // Safe to put in an address as they are: fixed words and ISO dates only.
    private List<String> params() {
        List<String> params = new ArrayList<>();
        if (timeClass != null) {
            params.add("time=" + timeClass);
        }
        if (color != null) {
            params.add("color=" + color);
        }
        if (from != null) {
            params.add("from=" + from);
        }
        if (to != null) {
            params.add("to=" + to);
        }
        return params;
    }

    private static String capitalise(String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }
}
