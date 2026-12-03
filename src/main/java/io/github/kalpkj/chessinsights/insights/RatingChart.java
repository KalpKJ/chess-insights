package io.github.kalpkj.chessinsights.insights;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Where everything goes on one time control's rating chart, in SVG units.
 * The template only draws what this works out, so the arithmetic is unit
 * tested without a browser.
 *
 * The plot is the area inside the margins. Days map to x (left to right),
 * ratings to y (bottom to top; SVG's y grows downwards, so a higher rating
 * gets a smaller y). The rating axis doesn't start at 0: a line chart shows
 * change, and 0 to 1,500 would flatten every change into a line.
 */
public final class RatingChart {

    public static final int WIDTH = 640;
    public static final int HEIGHT = 220;
    public static final int LEFT = 48;
    public static final int RIGHT = 56;
    public static final int TOP = 12;
    public static final int BOTTOM = 28;

    /** Steps a rating axis may use: always round numbers. */
    private static final int[] STEPS = {10, 20, 25, 50, 100, 200, 250, 500, 1000};

    private final String timeClass;
    private final List<Dot> dots;
    private final List<YTick> yTicks;
    private final List<XTick> xTicks;

    private RatingChart(String timeClass, List<Dot> dots, List<YTick> yTicks, List<XTick> xTicks) {
        this.timeClass = timeClass;
        this.dots = dots;
        this.yTicks = yTicks;
        this.xTicks = xTicks;
    }

    /** A chart of one time control's daily ratings, oldest first. */
    public static RatingChart of(String timeClass, List<RatingPoint> points) {
        int min = points.stream().mapToInt(RatingPoint::rating).min().orElseThrow();
        int max = points.stream().mapToInt(RatingPoint::rating).max().orElseThrow();
        int step = stepFor(max - min);
        // Widen to the round numbers around the data; never a zero-height range.
        int low = Math.floorDiv(min, step) * step;
        int high = Math.max(-Math.floorDiv(-max, step) * step, low + step);

        LocalDate first = points.get(0).day();
        LocalDate last = points.get(points.size() - 1).day();
        long days = ChronoUnit.DAYS.between(first, last);

        List<Dot> dots = points.stream()
                .map(p -> new Dot(x(p.day(), first, days), y(p.rating(), low, high), p.day(), p.rating()))
                .toList();

        List<YTick> yTicks = new ArrayList<>();
        for (int rating = low; rating <= high; rating += step) {
            yTicks.add(new YTick(rating, y(rating, low, high)));
        }

        List<XTick> xTicks = new ArrayList<>();
        for (int year = first.getYear() + 1; year <= last.getYear(); year++) {
            xTicks.add(new XTick(String.valueOf(year), x(LocalDate.of(year, 1, 1), first, days)));
        }
        return new RatingChart(timeClass, dots, yTicks, xTicks);
    }

    /** The smallest round step that splits the range into at most 5 parts. */
    private static int stepFor(int range) {
        for (int step : STEPS) {
            if (range <= step * 5) {
                return step;
            }
        }
        return STEPS[STEPS.length - 1];
    }

    private static double x(LocalDate day, LocalDate first, long days) {
        double plotWidth = WIDTH - LEFT - RIGHT;
        if (days == 0) {
            return LEFT + plotWidth / 2; // one day: nothing to spread over
        }
        return LEFT + plotWidth * ChronoUnit.DAYS.between(first, day) / days;
    }

    private static double y(int rating, int low, int high) {
        double plotHeight = HEIGHT - TOP - BOTTOM;
        return TOP + plotHeight * (high - rating) / (high - low);
    }

    public String timeClass() {
        return timeClass;
    }

    public List<Dot> dots() {
        return dots;
    }

    public List<YTick> yTicks() {
        return yTicks;
    }

    public List<XTick> xTicks() {
        return xTicks;
    }

    public Dot latest() {
        return dots.get(dots.size() - 1);
    }

    /** The line through every day, as SVG's polyline wants it: "x,y x,y ...". */
    public String line() {
        return dots.stream()
                // Locale.ROOT: always a decimal point, never a comma, whatever the machine's language.
                .map(d -> String.format(Locale.ROOT, "%.1f,%.1f", d.x(), d.y()))
                .collect(Collectors.joining(" "));
    }

    /** SVG's own coordinate space: "0 0 width height". */
    public String viewBox() {
        return "0 0 " + WIDTH + " " + HEIGHT;
    }

    // The plot's edges, for the template (which can't read the constants:
    // Thymeleaf forbids reaching static members from a template).

    public int plotLeft() {
        return LEFT;
    }

    public int plotRight() {
        return WIDTH - RIGHT;
    }

    public int plotTop() {
        return TOP;
    }

    public int plotBottom() {
        return HEIGHT - BOTTOM;
    }

    /** One day's rating, placed. */
    public record Dot(double x, double y, LocalDate day, int rating) {
    }

    /** A gridline and its label on the rating axis. */
    public record YTick(int rating, double y) {
    }

    /** The start of a year along the time axis. */
    public record XTick(String label, double x) {
    }
}
