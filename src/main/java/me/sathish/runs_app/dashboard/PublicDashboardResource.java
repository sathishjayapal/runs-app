package me.sathish.runs_app.dashboard;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public, read-only data for the home-page dashboard. Anyone can call it, so it is GET only and returns
 * nothing but the whitelisted aggregates in {@link PublicDashboardDTO}.
 *
 * <p>The security config permits only {@code GET /api/public/dashboard} without a login. POST, PUT and
 * DELETE on this path, and every other {@code /api} path, still require authentication.
 */
@RestController
@RequestMapping(value = "/api/public/dashboard", produces = MediaType.APPLICATION_JSON_VALUE)
public class PublicDashboardResource {

    private final PublicDashboardService service;

    public PublicDashboardResource(final PublicDashboardService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<PublicDashboardDTO> dashboard() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(service.getDashboard());
    }
}
