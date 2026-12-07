package io.github.kalpkj.chessinsights.insights;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * A small rating trend for the dashboard (#25): one line, no axes, in a
 * 160 × 40 box. Like {@link RatingChart}, the arithmetic is here so it can be
 * unit tested; the page only draws it, and says it in words (describe()) for
 * anyone who can't see it.
 */
public final class Sparkline {

    public static final int WIDTH = 160;
    public static final int HEIGHT = 40;
    /** Room on every side, so the line's own width isn't cut off. */
    private static final int PAD = 2;

    private final String timeClass;
    private final String points;
    private final int first;
    private final int last;

    private Sparkline(String timeClass, String points, int first, int last) {
        this.timeClass = timeClass;
        this.points = points;
        this.first = first;
        this.last = last;
    }

    /** A trend of one time control's daily ratings, oldest first. */
    public static Sparkline of(String timeClass, List<RatingPoint> days) {
        int min = days.stream().mapToInt(RatingPoint::rating).min().orElseThrow();
        int max = days.stream().mapToInt(RatingPoint::rating).max().orElseThrow();
        LocalDate start = days.get(0).day();
        long span = ChronoUnit.DAYS.between(start, days.get(days.size() - 1).day());
        double middle = HEIGHT / 2.0;

        String points;
        if (span == 0) {
            // One day: a short level line, so there's something to see.
            points = format(WIDTH / 2.0 - 10, middle) + " " + format(WIDTH / 2.0 + 10, middle);
        } else {
            points = days.stream().map(p -> {
                double x = PAD + (WIDTH - 2.0 * PAD) * ChronoUnit.DAYS.between(start, p.day()) / span;
                // SVG's y grows downwards: the highest rating gets the smallest y.
                double y = max == min ? middle : PAD + (HEIGHT - 2.0 * PAD) * (max - p.rating()) / (max - min);
                return format(x, y);
            }).collect(Collectors.joining(" "));
        }
        return new Sparkline(timeClass, points, days.get(0).rating(), days.get(days.size() - 1).rating());
    }

    private static String format(double x, double y) {
        return String.format(Locale.ROOT, "%.1f,%.1f", x, y);
    }

    public String timeClass() {
        return timeClass;
    }

    /** The line, as SVG's polyline wants it: "x,y x,y ...". */
    public String points() {
        return points;
    }

    public int first() {
        return first;
    }

    public int last() {
        return last;
    }

    public int change() {
        return last - first;
    }

    /** In words: "Blitz: from 1,500 to 1,520, up 20". */
    public String describe() {
        NumberFormat number = NumberFormat.getIntegerInstance(Locale.ENGLISH);
        String name = Character.toUpperCase(timeClass.charAt(0)) + timeClass.substring(1);
        if (change() == 0) {
            return name + ": " + number.format(last) + ", unchanged";
        }
        return "%s: from %s to %s, %s %s".formatted(name, number.format(first), number.format(last),
                change() > 0 ? "up" : "down", number.format(Math.abs(change())));
    }

    /** SVG's own coordinate space: "0 0 width height". */
    public String viewBox() {
        return "0 0 " + WIDTH + " " + HEIGHT;
    }
}
