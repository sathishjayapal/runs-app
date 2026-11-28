package me.sathish.runs_app.garmin_fit_import;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Only real runs may become "running". The old mapping sent every unrecognised Garmin type to "running",
 * so indoor cycling, walks and hikes were analyzed as runs by the AI coach.
 */
class GarminCsvParserActivityTypeTest {

    @ParameterizedTest
    @CsvSource({
            "Running, running",
            "Treadmill Running, running",
            "Trail Running, running",
            "Track Running, running",
            "Virtual Run, running",
            "Strength Training, strength_training",
            "Elliptical, elliptical",
            "Indoor Cycling, cycling",
            "Cycling, cycling",
            "Mountain Biking, cycling",
            "Walking, walking",
            "Hiking, hiking",
            "Pool Swim, other",
            "Yoga, other"
    })
    void mapsGarminTypes(String garminType, String expected) {
        assertThat(GarminCsvParser.normalizeActivityType(garminType)).isEqualTo(expected);
    }

    @Test
    void indoorCyclingRowIsNotImportedAsARun() throws Exception {
        String csv = """
                Activity Type,Date,Favorite,Title,Distance,Calories,Time,Avg HR,Max HR
                Indoor Cycling,2026-11-16 20:15:56,false,Indoor Cycling,0.00,210,00:20:01,140,160
                Running,2026-11-14 11:33:57,false,Burke - Base,6.22,803,01:23:10,150,169
                """;

        List<FitActivityData> rows = new GarminCsvParser()
                .parse(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), "test.csv");

        assertThat(rows).extracting(FitActivityData::getActivityType).containsExactly("cycling", "running");
        assertThat(rows.get(1).getDistanceMiles()).isEqualTo(6.22);
    }
}
