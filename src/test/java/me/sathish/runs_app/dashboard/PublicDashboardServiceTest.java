package me.sathish.runs_app.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import me.sathish.runs_app.garmin_run.GarminRun;
import org.junit.jupiter.api.Test;

/** Pure unit tests (no Spring, no database, no Docker). */
class PublicDashboardServiceTest {

    // A Wednesday, so "this week" starts Monday 2026-12-07.
    private static final Instant NOW = Instant.parse("2026-12-09T12:00:00Z");

    private static GarminRun run(String type, String date, String miles, String elapsed) {
        final GarminRun r = new GarminRun();
        r.setActivityType(type);
        r.setActivityDate(date);
        r.setDistance(miles);
        r.setElapsedTime(elapsed);
        r.setActivityName("PRIVATE NAME " + date);
        r.setActivityId("PRIVATE-ID-" + date);
        r.setCalories("999");
        r.setMaxHeartRate("188");
        return r;
    }

    @Test
    void totalsAndPaceAreComputedFromRunningActivities() {
        final PublicDashboardDTO dto = PublicDashboardService.build(
                List.of(
                        run("running", "2026-12-08T07:00:00", "5.00", "00:45:00"), // 9:00 /mi
                        run("Running", "2026-12-02T07:00:00", "3.00", "00:30:00")), // 10:00 /mi
                null,
                NOW);

        assertThat(dto.totals().runs()).isEqualTo(2);
        assertThat(dto.totals().totalMiles()).isEqualTo(8.0);
        assertThat(dto.totals().longestRunMiles()).isEqualTo(5.0);
        assertThat(dto.totals().avgPaceMinPerMile()).isEqualTo(9.38); // 75 min / 8 mi
        assertThat(dto.recentRuns().get(0).date()).isEqualTo("2026-12-08");
        assertThat(dto.recentRuns().get(0).pace()).isEqualTo("9:00");
    }

    @Test
    void walkLikeRunsAreLeftOffTheDashboard() {
        final PublicDashboardDTO dto = PublicDashboardService.build(
                List.of(
                        run("running", "2026-12-08T07:00:00", "5.00", "00:45:00"), // 9:00 /mi, kept
                        run("running", "2026-12-07T07:00:00", "3.00", "01:05:00"), // 21:40 /mi, walk
                        run("running", "2026-12-06T07:00:00", "4.00", "02:40:00")), // 40:00 /mi, walk
                null,
                NOW);

        assertThat(dto.totals().runs()).isEqualTo(1);
        assertThat(dto.totals().totalMiles()).isEqualTo(5.0);
        assertThat(dto.recentRuns()).hasSize(1);
    }

    @Test
    void weeklySeriesHasTwelveWeeksOldestFirstWithEmptyWeeksFilled() {
        final PublicDashboardDTO dto = PublicDashboardService.build(
                List.of(run("running", "2026-12-08T07:00:00", "5.00", "00:45:00")), null, NOW);

        assertThat(dto.weekly()).hasSize(PublicDashboardService.WEEKS);
        assertThat(dto.weekly().get(11).weekStart()).isEqualTo("2026-12-07");
        assertThat(dto.weekly().get(11).miles()).isEqualTo(5.0);
        assertThat(dto.weekly().get(0).miles()).isEqualTo(0.0);
        assertThat(dto.weekly().get(0).weekStart()).isEqualTo("2026-09-21");
    }

    @Test
    void recentRunsAreCappedAndNewestFirst() {
        final List<GarminRun> runs = new java.util.ArrayList<>();
        for (int d = 1; d <= 15; d++) {
            runs.add(run("running", "2026-11-%02dT07:00:00".formatted(d), "3.00", "00:30:00"));
        }
        final PublicDashboardDTO dto = PublicDashboardService.build(runs, null, NOW);

        assertThat(dto.recentRuns()).hasSize(PublicDashboardService.RECENT_RUNS);
        assertThat(dto.recentRuns().get(0).date()).isEqualTo("2026-11-15");
    }

    @Test
    void malformedRowsAreSkippedInsteadOfBreakingThePage() {
        final PublicDashboardDTO dto = PublicDashboardService.build(
                List.of(
                        run("running", "not-a-date", "5.0", "00:45:00"),
                        run("running", "2026-12-08T07:00:00", "abc", "00:45:00"),
                        run("running", "2026-12-08T07:00:00", "0.00", "00:45:00"),
                        run("running", "2026-12-08T07:00:00", "4.00", null)),
                null,
                NOW);

        assertThat(dto.totals().runs()).isEqualTo(1);
        assertThat(dto.recentRuns().get(0).pace()).isEqualTo("-"); // no elapsed time -> no pace
    }

    @Test
    void emptyDataGivesAnEmptyButValidDashboard() {
        final PublicDashboardDTO dto = PublicDashboardService.build(List.of(), null, NOW);

        assertThat(dto.totals().runs()).isZero();
        assertThat(dto.totals().avgPaceMinPerMile()).isNull();
        assertThat(dto.recentRuns()).isEmpty();
        assertThat(dto.weekly()).hasSize(PublicDashboardService.WEEKS);
    }

    @Test
    void privateDataNeverAppearsInThePublicPayload() throws Exception {
        final PublicDashboardDTO dto = PublicDashboardService.build(
                List.of(run("running", "2026-12-08T07:00:00", "5.00", "00:45:00")), null, NOW);
        final String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(dto);

        assertThat(json).doesNotContain("PRIVATE").doesNotContain("999").doesNotContain("188");
    }

    @Test
    void thePublicPayloadOnlyContainsWhitelistedFields() {
        // Adding a field to any of these records is a privacy decision: this test makes it a conscious one.
        assertThat(fields(PublicDashboardDTO.Totals.class))
                .containsExactly("runs", "totalMiles", "avgPaceMinPerMile", "longestRunMiles");
        assertThat(fields(PublicDashboardDTO.WeekPoint.class)).containsExactly("weekStart", "miles", "runs");
        assertThat(fields(PublicDashboardDTO.RunRow.class)).containsExactly("date", "miles", "pace");
        assertThat(fields(PublicDashboardDTO.LatestAnalysis.class))
                .containsExactly("analyzedAt", "totalRuns", "totalMiles", "summary");
        assertThat(fields(PublicDashboardDTO.class))
                .containsExactly("totals", "weekly", "recentRuns", "latestAnalysis", "generatedAt");
    }

    private static List<String> fields(Class<? extends Record> type) {
        return Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName).toList();
    }
}
