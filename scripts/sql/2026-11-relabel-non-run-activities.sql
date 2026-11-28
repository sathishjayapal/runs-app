-- Relabel activities that the old GarminCsvParser.normalizeActivityType stored as 'running'.
-- Before the Nov 2026 fix, every Garmin type other than strength and elliptical fell through to 'running',
-- so indoor cycling, walks and hikes were analyzed as runs by the AI coach.
--
-- Preferred fix: re-import the full Garmin CSV after deploying the new parser. The importer compares
-- activityType and marks changed rows UPDATED, which also evicts the analyzer's cached analyses.
-- Use this script only for rows the CSV no longer covers. Garmin's original type isn't stored, so this
-- guesses from the activity name. Review the preview before running the UPDATEs.

-- 1. Preview: what would change.
SELECT id, activity_date, activity_name, distance, elapsed_time,
       CASE
           WHEN activity_name ~* '(cycl|bike|biking|ride)' THEN 'cycling'
           WHEN activity_name ~* 'walk'                   THEN 'walking'
           WHEN activity_name ~* 'hik'                    THEN 'hiking'
           WHEN activity_name ~* '(swim|yoga|rowing|pilates)' THEN 'other'
       END AS new_type
FROM garmin_run
WHERE activity_type = 'running'
  AND activity_name !~* 'run'
  AND activity_name ~* '(cycl|bike|biking|ride|walk|hik|swim|yoga|rowing|pilates)'
ORDER BY activity_date DESC;

-- 2. Apply, in one transaction. Check the row count matches the preview, then COMMIT (or ROLLBACK).
BEGIN;

UPDATE garmin_run
SET activity_type = CASE
        WHEN activity_name ~* '(cycl|bike|biking|ride)' THEN 'cycling'
        WHEN activity_name ~* 'walk'                   THEN 'walking'
        WHEN activity_name ~* 'hik'                    THEN 'hiking'
        ELSE 'other'
    END,
    updated_at = NOW()
WHERE activity_type = 'running'
  AND activity_name !~* 'run'
  AND activity_name ~* '(cycl|bike|biking|ride|walk|hik|swim|yoga|rowing|pilates)';

-- 2b. Rows reviewed by id on 27 Nov 2026: their names have no keyword the filter above can match.
--     Cardio x4, Floor Climb and Row Indoor all have 0 mi; "Rainbow falls down hill" is the descent of a hike.
--     Expected: UPDATE 6, then UPDATE 1. Row 10532 (Treadmill Running, 0 mi, 1 s) is a run that was stopped
--     at once, not a mislabel, so it stays.
UPDATE garmin_run SET activity_type = 'other', updated_at = NOW()
WHERE activity_type = 'running' AND id IN (10310, 10392, 10509, 10795, 10599, 10775);

UPDATE garmin_run SET activity_type = 'hiking', updated_at = NOW()
WHERE activity_type = 'running' AND id = 10500;

-- Expected after both: running 631, elliptical 57, walking 62, strength_training 48, hiking 20, other 11, cycling 3.
SELECT activity_type, count(*) FROM garmin_run GROUP BY 1 ORDER BY 2 DESC;

-- COMMIT;
-- ROLLBACK;
