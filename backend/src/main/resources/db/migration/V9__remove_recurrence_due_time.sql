
-- HomeSync - V9: eliminar due_time de las reglas de recurrencia

ALTER TABLE task_recurrence_rules
    DROP CONSTRAINT ck_recurrence_time_order;

ALTER TABLE task_recurrence_rules
    DROP COLUMN due_time;
