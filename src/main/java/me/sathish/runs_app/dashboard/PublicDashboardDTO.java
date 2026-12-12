package me.sathish.runs_app.dashboard;

import java.util.List;

/**
 * What the public, read-only dashboard is allowed to show. This is a deliberate whitelist: nothing here
 * carries activity names, activity IDs, calories, heart rate, who created a run, or any journal text.
 * Adding a field to this record is a privacy decision, so keep it small.
 */
public record PublicDashboardDTO(
        Totals totals,
        List<WeekPoint> weekly,
        List<RunRow> recentRuns,
        LatestAnalysis latestAnalysis,
        String generatedAt) {

    /** Lifetime totals over running activities only. {@code avgPaceMinPerMile} is null when there is no distance. */
    public record Totals(int runs, double totalMiles, Double avgPaceMinPerMile, double longestRunMiles) {}

    /** One week (Monday start) of running. */
    public record WeekPoint(String weekStart, double miles, int runs) {}

    /** One run: date, distance and pace only. */
    public record RunRow(String date, double miles, String pace) {}

    /**
     * The newest stored AI analysis, reduced to its headline. Insights and risk flags are left out on
     * purpose: they are free text from the model and can echo private journal notes.
     */
    public record LatestAnalysis(String analyzedAt, int totalRuns, double totalMiles, String summary) {}
}
