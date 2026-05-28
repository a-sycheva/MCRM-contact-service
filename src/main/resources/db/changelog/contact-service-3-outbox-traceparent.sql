--liquibase formatted sql

--changeset contact-service:contact-service-3-outbox-trace-parent
--comment Колонка trace_parent — W3C-traceparent для сквозного трейсинга через outbox
ALTER TABLE outbox ADD COLUMN trace_parent VARCHAR(64);
--rollback ALTER TABLE outbox DROP COLUMN trace_parent;
