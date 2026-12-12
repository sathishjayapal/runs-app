package me.sathish.runs_app.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** The public endpoint is read-only by construction. Pure unit tests (no Spring, no Docker). */
class PublicDashboardResourceTest {

    private final PublicDashboardService service = mock(PublicDashboardService.class);

    @Test
    void returnsTheDashboardWithNoStoreCaching() {
        when(service.getDashboard())
                .thenReturn(new PublicDashboardDTO(
                        new PublicDashboardDTO.Totals(0, 0, null, 0), List.of(), List.of(), null, "now"));

        final ResponseEntity<PublicDashboardDTO> response = new PublicDashboardResource(service).dashboard();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    }

    @Test
    void theControllerExposesExactlyOneGetHandlerAndNoWriteHandlers() {
        final Method[] methods = PublicDashboardResource.class.getDeclaredMethods();

        assertThat(Arrays.stream(methods).filter(m -> m.isAnnotationPresent(GetMapping.class))).hasSize(1);
        for (final Method m : methods) {
            assertThat(m.isAnnotationPresent(PostMapping.class)).as(m.getName() + " POST").isFalse();
            assertThat(m.isAnnotationPresent(PutMapping.class)).as(m.getName() + " PUT").isFalse();
            assertThat(m.isAnnotationPresent(DeleteMapping.class)).as(m.getName() + " DELETE").isFalse();
            assertThat(m.isAnnotationPresent(PatchMapping.class)).as(m.getName() + " PATCH").isFalse();
            assertThat(m.isAnnotationPresent(RequestMapping.class)).as(m.getName() + " generic").isFalse();
        }
    }
}
