CREATE TABLE `body_measurements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL);
CREATE TABLE `body_measurement_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `body_measurement_id` INTEGER NOT NULL, `value` TEXT NOT NULL, `time` TEXT NOT NULL, FOREIGN KEY(`body_measurement_id`) REFERENCES `body_measurements`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE );
CREATE INDEX `index_body_measurement_entries_id` ON `body_measurement_entries` (`id`);
CREATE INDEX `index_body_measurement_entries_body_measurement_id` ON `body_measurement_entries` (`body_measurement_id`);
CREATE INDEX `index_body_measurement_entries_time` ON `body_measurement_entries` (`time`);
CREATE TABLE `exercise` (`exercise_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `exercise_name` TEXT NOT NULL, `exercise_type` TEXT NOT NULL, `exercise_main_muscles` TEXT NOT NULL, `exercise_secondary_muscles` TEXT NOT NULL, `exercise_tertiary_muscles` TEXT NOT NULL, `exercise_goal` TEXT NOT NULL);
CREATE INDEX `index_exercise_exercise_name` ON `exercise` (`exercise_name`);
CREATE INDEX `index_exercise_exercise_type` ON `exercise` (`exercise_type`);
CREATE INDEX `index_exercise_exercise_main_muscles` ON `exercise` (`exercise_main_muscles`);
CREATE TABLE `routine` (`routine_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `routine_name` TEXT NOT NULL);
CREATE TABLE `exercise_with_routine` (`routine_id` INTEGER NOT NULL, `exercise_id` INTEGER NOT NULL, `order_index` INTEGER NOT NULL, PRIMARY KEY(`routine_id`, `exercise_id`), FOREIGN KEY(`routine_id`) REFERENCES `routine`(`routine_id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`exercise_id`) REFERENCES `exercise`(`exercise_id`) ON UPDATE NO ACTION ON DELETE CASCADE );
CREATE INDEX `index_exercise_with_routine_exercise_id` ON `exercise_with_routine` (`exercise_id`);
CREATE TABLE `goal` (`goal_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `goal_routine_id` INTEGER NOT NULL, `goal_exercise_id` INTEGER NOT NULL, `goal_min_reps` INTEGER NOT NULL, `goal_max_reps` INTEGER NOT NULL, `goal_sets` INTEGER NOT NULL, `goal_rest_time` INTEGER NOT NULL, `goal_duration_millis` INTEGER NOT NULL, `goal_distance` REAL NOT NULL, `goal_distance_unit` TEXT NOT NULL, `goal_calories` REAL NOT NULL, FOREIGN KEY(`goal_routine_id`) REFERENCES `routine`(`routine_id`) ON UPDATE NO ACTION ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED, FOREIGN KEY(`goal_exercise_id`) REFERENCES `exercise`(`exercise_id`) ON UPDATE NO ACTION ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED);
CREATE INDEX `index_goal_goal_routine_id` ON `goal` (`goal_routine_id`);
CREATE INDEX `index_goal_goal_exercise_id` ON `goal` (`goal_exercise_id`);
CREATE TABLE `workout` (`workout_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workout_routine_id` INTEGER NOT NULL, `workout_name` TEXT NOT NULL, `workout_start_date` TEXT NOT NULL, `workout_end_date` TEXT, `workout_notes` TEXT NOT NULL, `workout_body_weight` TEXT, FOREIGN KEY(`workout_routine_id`) REFERENCES `routine`(`routine_id`) ON UPDATE NO ACTION ON DELETE CASCADE );
CREATE INDEX `index_workout_workout_routine_id` ON `workout` (`workout_routine_id`);
CREATE TABLE `workout_with_exercise` (`workout_id` INTEGER NOT NULL, `exercise_id` INTEGER NOT NULL, `order_index` INTEGER NOT NULL, PRIMARY KEY(`workout_id`, `exercise_id`), FOREIGN KEY(`workout_id`) REFERENCES `workout`(`workout_id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`exercise_id`) REFERENCES `exercise`(`exercise_id`) ON UPDATE NO ACTION ON DELETE CASCADE );
CREATE INDEX `index_workout_with_exercise_exercise_id` ON `workout_with_exercise` (`exercise_id`);
CREATE TABLE `workout_goal` (`workout_goal_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workout_goal_workout_id` INTEGER NOT NULL, `workout_goal_exercise_id` INTEGER NOT NULL, `workout_goal_min_reps` INTEGER NOT NULL, `workout_goal_max_reps` INTEGER NOT NULL, `workout_goal_sets` INTEGER NOT NULL, `workout_goal_rest_time` INTEGER NOT NULL, `workout_goal_duration_millis` INTEGER NOT NULL, `workout_goal_distance` REAL NOT NULL, `workout_goal_distance_unit` TEXT NOT NULL, `workout_goal_calories` REAL NOT NULL, FOREIGN KEY(`workout_goal_workout_id`) REFERENCES `workout`(`workout_id`) ON UPDATE NO ACTION ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED, FOREIGN KEY(`workout_goal_exercise_id`) REFERENCES `exercise`(`exercise_id`) ON UPDATE NO ACTION ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED);
CREATE INDEX `index_workout_goal_workout_goal_workout_id` ON `workout_goal` (`workout_goal_workout_id`);
CREATE INDEX `index_workout_goal_workout_goal_exercise_id` ON `workout_goal` (`workout_goal_exercise_id`);
CREATE TABLE `exercise_set` (`exercise_set_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `exercise_set_workout_id` INTEGER NOT NULL, `exercise_set_exercise_id` INTEGER NOT NULL, `exercise_set_weight` REAL, `exercise_set_weight_unit` TEXT, `exercise_set_reps` INTEGER, `exercise_set_time` INTEGER, `exercise_set_distance` REAL, `exercise_set_distance_unit` TEXT, `exercise_set_kcal` REAL, `workout_exercise_set_index` INTEGER NOT NULL, FOREIGN KEY(`exercise_set_workout_id`) REFERENCES `workout`(`workout_id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`exercise_set_exercise_id`) REFERENCES `exercise`(`exercise_id`) ON UPDATE NO ACTION ON DELETE CASCADE );
CREATE INDEX `index_exercise_set_exercise_set_workout_id` ON `exercise_set` (`exercise_set_workout_id`);
CREATE INDEX `index_exercise_set_exercise_set_exercise_id` ON `exercise_set` (`exercise_set_exercise_id`);
CREATE TABLE `plan` (`plan_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `plan_name` TEXT NOT NULL, `plan_description` TEXT NOT NULL, `plan_item_count` INTEGER NOT NULL);
CREATE TABLE `plan_item` (`plan_item_plan_id` INTEGER NOT NULL, `plan_item_routine_id` INTEGER NOT NULL, `plan_item_order_index` INTEGER NOT NULL, PRIMARY KEY(`plan_item_plan_id`, `plan_item_routine_id`), FOREIGN KEY(`plan_item_plan_id`) REFERENCES `plan`(`plan_id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`plan_item_routine_id`) REFERENCES `routine`(`routine_id`) ON UPDATE NO ACTION ON DELETE CASCADE );
CREATE INDEX `index_plan_item_plan_item_plan_id` ON `plan_item` (`plan_item_plan_id`);
CREATE INDEX `index_plan_item_plan_item_routine_id` ON `plan_item` (`plan_item_routine_id`);
CREATE TABLE `plan_item_schedule` (`plan_item_schedule_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `plan_item_schedule_plan_id` INTEGER NOT NULL, `plan_item_routine_id` INTEGER, `plan_item_schedule_date` TEXT NOT NULL, FOREIGN KEY(`plan_item_routine_id`) REFERENCES `routine`(`routine_id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`plan_item_schedule_plan_id`) REFERENCES `plan`(`plan_id`) ON UPDATE NO ACTION ON DELETE CASCADE );
CREATE VIEW `body_measurements_with_latest_entries` AS SELECT body_measurements.*,
                      latest_body_measurement_entry.id AS bme_id,
                      latest_body_measurement_entry.body_measurement_id as bme_body_measurement_id,
                      latest_body_measurement_entry.value as bme_value,
                      latest_body_measurement_entry.time as bme_time
                 FROM body_measurements
                      LEFT JOIN (SELECT *
                                   FROM body_measurement_entries AS bme1
                                  WHERE bme1.time IN (SELECT MAX(bme2.time)
                                                             FROM body_measurement_entries AS bme2
                                                             WHERE bme2.body_measurement_id = bme1.body_measurement_id
                                                            GROUP BY bme2.body_measurement_id)
                                  GROUP BY bme1.body_measurement_id
                                  ORDER BY bme1.id DESC) AS latest_body_measurement_entry
                             ON body_measurements.id = latest_body_measurement_entry.body_measurement_id;
CREATE VIEW `routine_with_exercise_names` AS SELECT routine_id, routine_name, GROUP_CONCAT(exercise_name, ', ') as exercise_names from (SELECT routine.*, exercise.exercise_name , ewr.order_index FROM exercise_with_routine ewr LEFT JOIN routine ON routine.routine_id = ewr.routine_id LEFT JOIN exercise ON exercise.exercise_id = ewr.exercise_id ORDER BY ewr.routine_id, ewr.order_index) GROUP BY routine_id;
