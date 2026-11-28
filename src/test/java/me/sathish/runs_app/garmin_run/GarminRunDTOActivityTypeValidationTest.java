package me.sathish.runs_app.garmin_run;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** The types the CSV parser now emits must pass the same validation as the add/edit forms and the API. */
class GarminRunDTOActivityTypeValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @ParameterizedTest
    @ValueSource(strings = {"running", "strength_training", "elliptical", "cycling", "walking", "hiking", "other"})
    void acceptsEveryTypeTheParserEmits(String type) {
        assertThat(validator.validateProperty(dto(type), "activityType")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Running", "swimming", "run"})
    void rejectsAnythingElse(String type) {
        assertThat(validator.validateProperty(dto(type), "activityType"))
                .extracting(v -> v.getMessage())
                .containsExactly("Activity type must be running, strength_training, elliptical, cycling, walking, hiking, or other");
    }

    private static GarminRunDTO dto(String type) {
        GarminRunDTO dto = new GarminRunDTO();
        dto.setActivityType(type);
        return dto;
    }
}
