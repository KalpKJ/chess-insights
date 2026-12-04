package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The filters in an address: reading them, describing them, and turning them into SQL. Plain unit tests. */
class FiltersTest {

    private static final Filters ALL_FOUR =
            new Filters("blitz", "white", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

    @Test
    void readsTheFourFilters() {
        assertThat(Filters.parse("blitz", "white", "2026-10-01", "2026-10-31")).isEqualTo(ALL_FOUR);
    }

    @ParameterizedTest(name = "time={0} color={1} from={2} to={3}")
    @CsvSource(nullValues = "null", value = {
            "null, null, null, null",
            "'', '', '', ''",                         // an empty form
            "hyperbullet, green, yesterday, 2026-13-45",  // nothing it knows
            "any, both, null, null",                  // the form's "everything" choices
    })
    void ignoresWhatItDoesNotKnow(String time, String color, String from, String to) {
        assertThat(Filters.parse(time, color, from, to)).isEqualTo(Filters.NONE);
    }

    @Test
    void readsTimeControlAndColourInAnyCase() {
        assertThat(Filters.parse("BLITZ", "Black", null, null)).isEqualTo(new Filters("blitz", "black", null, null));
    }

    @Test
    void describesWhatItShows() {
        assertThat(ALL_FOUR.describe()).isEqualTo("Blitz games as White, from 1 October 2026 to 31 October 2026");
        assertThat(new Filters(null, "black", null, LocalDate.of(2026, 10, 31)).describe())
                .isEqualTo("Games as Black, up to 31 October 2026");
        assertThat(new Filters("rapid", null, LocalDate.of(2026, 10, 1), null).describe())
                .isEqualTo("Rapid games, from 1 October 2026");
        assertThat(Filters.NONE.any()).isFalse();
        assertThat(ALL_FOUR.any()).isTrue();
    }

    @Test
    void turnsDaysIntoMomentsWhereThePlayerIs() {
        // Winnipeg is 5 hours behind UTC in October.
        Object[] args = ALL_FOUR.sqlArgs(ZoneId.of("America/Winnipeg"));

        assertThat(args).containsExactly(
                "blitz", "blitz",
                "white", "white",
                OffsetDateTime.parse("2026-10-01T05:00Z"), OffsetDateTime.parse("2026-10-01T05:00Z"),
                // "to 31 October" includes all of the 31st: up to the start of 1 November.
                OffsetDateTime.parse("2026-11-01T05:00Z"), OffsetDateTime.parse("2026-11-01T05:00Z"));
    }

    @Test
    void passesNullsForFiltersThatAreOff() {
        assertThat(Filters.NONE.sqlArgs(ZoneId.of("UTC"))).containsOnlyNulls().hasSize(8);
    }

    @Test
    void dropsJustTheColourForPagesThatChooseItThemselves() {
        assertThat(ALL_FOUR.withoutColour())
                .isEqualTo(new Filters("blitz", null, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)));
    }

    @Test
    void writesItselfIntoAnAddress() {
        assertThat(ALL_FOUR.query()).isEqualTo("?time=blitz&color=white&from=2026-10-01&to=2026-10-31");
        assertThat(new Filters("blitz", null, null, null).and()).isEqualTo("&time=blitz");
        assertThat(Filters.NONE.query()).isEmpty();
        assertThat(Filters.NONE.and()).isEmpty();
    }
}
