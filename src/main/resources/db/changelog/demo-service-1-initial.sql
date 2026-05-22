--liquibase formatted sql

--changeset demo-service:demo-service-1-initial-persons-table
--comment Начальная схема: таблица persons для хранения контактов
CREATE TABLE persons (
    id         UUID         NOT NULL,
    full_name  VARCHAR(255) NOT NULL,
    email      VARCHAR(320) NOT NULL,
    phone      VARCHAR(50),
    created_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_persons PRIMARY KEY (id)
);
--rollback DROP TABLE persons;

--changeset demo-service:demo-service-1-initial-uq-persons-email
--comment Уникальный индекс на email — гарантирует уникальность на уровне БД
ALTER TABLE persons ADD CONSTRAINT uq_persons_email UNIQUE (email);
--rollback ALTER TABLE persons DROP CONSTRAINT uq_persons_email;
