--liquibase formatted sql

--changeset contact-service:contact-service-2-outbox-table
--comment Таблица outbox — событие пишется атомарно с бизнес-данными в одной транзакции
CREATE TABLE outbox (
    id             UUID         NOT NULL,
    aggregate_type VARCHAR(64)  NOT NULL,
    aggregate_id   UUID         NOT NULL,
    event_type     VARCHAR(64)  NOT NULL,
    payload        TEXT         NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL,
    published_at   TIMESTAMPTZ,
    CONSTRAINT pk_outbox PRIMARY KEY (id)
);
--rollback DROP TABLE outbox;

--changeset contact-service:contact-service-2-outbox-unpublished-index
--comment Частичный индекс — поллер выбирает только недоставленные события
CREATE INDEX idx_outbox_unpublished ON outbox (created_at) WHERE published_at IS NULL;
--rollback DROP INDEX idx_outbox_unpublished;
