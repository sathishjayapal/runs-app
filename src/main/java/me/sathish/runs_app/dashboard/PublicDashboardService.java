package me.sathish.runs_app.dashboard;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import me.sathish.runs_app.dashboard.PublicDashboardDTO.LatestAnalysis;
import me.sathish.runs_app.dashboard.PublicDashboardDTO.RunRow;
import me.sathish.runs_app.dashboard.PublicDashboardDTO.Totals;
import me.sathish.runs_app.dashboard.PublicDashboardDTO.WeekPoint;
import me.sathish.runs_app.garmin_run.GarminRun;
import me.sathish.runs_app.garmin_run.GarminRunRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Builds the public, read-only dashboard. Everything is computed from stored data; nothing here calls an LLM
 * or writes anything, so a public visitor can never trigger work or change data.
 *
 * <p>The result is cached for a minute so a busy public page cannot turn into repeated database scans or
 * repeated calls to the analyzer.
 */
@Service
@Slf4j
public class PublicDashboardService {

    static final int WEEKS = 12;
    static final int RECENT_RUNS = 10;
    /** Slower than this (min/mile) is treated as a walk or a bad timer and left off the public dashboard. */
    static final double MAX_RUN_PACE_MIN_PER_MILE = 20.0;

    private static final int MAX_SUMMARY_CHARS = 1200;
    private static final Duration CACHE_TTL = Duration.ofSeconds(60);
    private static final Duration ANALYZER_READ_TIMEOUT = Duration.ofSeconds(5);

    private final GarminRunRepository garminRunRepository;
    private final RestClient analyzerClient;

    private volatile Cached cached;

    public PublicDashboardService(
            final GarminRunRepository garminRunRepository,
            @Value("${runs-ai-analyzer.base-url}") final String analyzerBaseUrl) {
        this.garminRunRepository = garminRunRepository;
        final JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(ANALYZER_READ_TIMEOUT);
        this.analyzerClient =
                RestClient.builder().baseUrl(analyzerBaseUrl).requestFactory(factory).build();
    }

    public PublicDashboardDTO getDashboard() {
        final Cached snapshot = cached;
        if (snapshot != null && snapshot.expiresAt().isAfter(Instant.now())) {
            return snapshot.dashboard();
        }
        final PublicDashboardDTO fresh = build(
                garminRunRepository.findByActivityTypeIgnoreCase("running"),
                fetchLatestAnalysis(),
                Instant.now());
        cached = new Cached(fresh, Instant.now().plus(CACHE_TTL));
        return fresh;
    }

    /** Pure function of its inputs, so it can be unit tested without a database. */
    static PublicDashboardDTO build(
            final List<GarminRun> runs, final LatestAnalysis analysis, final Instant now) {
        final List<Parsed> parsed = new ArrayList<>();
        for (final GarminRun run : runs) {
            final Parsed p = parse(run);
            if (p != null) {
                parsed.add(p);
            }
        }

        double totalMiles = 0;
        long timedSeconds = 0;
        double timedMiles = 0;
        double longest = 0;
        for (final Parsed p : parsed) {
            totalMiles += p.miles();
            longest = Math.max(longest, p.miles());
            if (p.seconds() > 0) {
                timedSeconds += p.seconds();
                timedMiles += p.miles();
            }
        }
        final Double avgPace = timedMiles > 0 ? round2(timedSeconds / 60.0 / timedMiles) : null;
        final Totals totals = new Totals(parsed.size(), round2(totalMiles), avgPace, round2(longest));

        final LocalDate today = now.atOffset(ZoneOffset.UTC).toLocalDate();
        final LocalDate thisWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        final List<WeekPoint> weekly = new ArrayList<>();
        for (int i = WEEKS - 1; i >= 0; i--) {
            final LocalDate weekStart = thisWeek.minusWeeks(i);
            double miles = 0;
            int count = 0;
            for (final Parsed p : parsed) {
                final LocalDate d = p.dateTime().toLocalDate();
                if (!d.isBefore(weekStart) && d.isBefore(weekStart.plusWeeks(1))) {
                    miles += p.miles();
                    count++;
                }
            }
            weekly.add(new WeekPoint(weekStart.toString(), round2(miles), count));
        }

        final List<RunRow> recent = parsed.stream()
                .sorted(Comparator.comparing(Parsed::dateTime).reversed())
                .limit(RECENT_RUNS)
                .map(p -> new RunRow(
                        p.dateTime().toLocalDate().toString(), round2(p.miles()), formatPace(p.seconds(), p.miles())))
                .toList();

        return new PublicDashboardDTO(totals, weekly, recent, analysis, now.toString());
    }

    private static Parsed parse(final GarminRun run) {
        try {
            if (run.getActivityDate() == null || run.getDistance() == null) {
                return null;
            }
            final double miles = Double.parseDouble(run.getDistance().trim());
            if (!(miles > 0)) {
                return null;
            }
            final String rawDate = run.getActivityDate().trim();
            final LocalDateTime dateTime = rawDate.length() > 10
                    ? LocalDateTime.parse(rawDate.substring(0, 19))
                    : LocalDate.parse(rawDate).atStartOfDay();
            final long seconds = parseSeconds(run.getElapsedTime());
            if (seconds > 0 && seconds / 60.0 / miles > MAX_RUN_PACE_MIN_PER_MILE) {
                return null;
            }
            return new Parsed(dateTime, miles, seconds);
        } catch (final RuntimeException e) {
            return null; // one malformed row must not break the public page
        }
    }

    private static long parseSeconds(final String hhmmss) {
        if (hhmmss == null || !hhmmss.matches("\\d{2}:\\d{2}:\\d{2}")) {
            return 0;
        }
        final String[] parts = hhmmss.split(":");
        return Long.parseLong(parts[0]) * 3600 + Long.parseLong(parts[1]) * 60 + Long.parseLong(parts[2]);
    }

    static String formatPace(final long seconds, final double miles) {
        if (seconds <= 0 || miles <= 0) {
            return "-";
        }
        final long perMile = Math.round(seconds / miles);
        return "%d:%02d".formatted(perMile / 60, perMile % 60);
    }

    private static double round2(final double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private LatestAnalysis fetchLatestAnalysis() {
        try {
            final List<Map<String, Object>> docs = analyzerClient
                    .get()
                    .uri("/api/v1/rag/recent?limit=1")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (docs == null || docs.isEmpty()) {
                return null;
            }
            final Map<String, Object> doc = docs.get(0);
            final Object summary = doc.get("summary");
            if (summary == null) {
                return null;
            }
            String text = summary.toString();
            if (text.length() > MAX_SUMMARY_CHARS) {
                text = text.substring(0, MAX_SUMMARY_CHARS) + "…";
            }
            return new LatestAnalysis(
                    doc.get("createdAt") == null ? null : doc.get("createdAt").toString(),
                    doc.get("totalRuns") instanceof Number n ? n.intValue() : 0,
                    doc.get("totalDistanceMiles") instanceof Number n ? round2(n.doubleValue()) : 0,
                    text);
        } catch (final Exception e) {
            // The dashboard still renders without the analysis section.
            log.warn("Latest analysis unavailable for the public dashboard: {}", e.getMessage());
            return null;
        }
    }

    private record Parsed(LocalDateTime dateTime, double miles, long seconds) {}

    private record Cached(PublicDashboardDTO dashboard, Instant expiresAt) {}
}
