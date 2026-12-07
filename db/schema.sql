-- 담당: 고영창 (공통) | 공통 계약 v2.0 11장 — 테이블 5개
-- 실행: python db/init_db.py --reset  (기존 테이블을 지우고 다시 만든다)

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS reservation;
DROP TABLE IF EXISTS time_slot;
DROP TABLE IF EXISTS doctor;
DROP TABLE IF EXISTS department;
DROP TABLE IF EXISTS member;
SET FOREIGN_KEY_CHECKS = 1;

CREATE TABLE member (
    member_id      BIGINT       NOT NULL AUTO_INCREMENT,
    login_id       VARCHAR(20)  NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,
    role           VARCHAR(10)  NOT NULL DEFAULT 'USER',
    account_status VARCHAR(10)  NOT NULL DEFAULT 'ACTIVE',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (member_id),
    UNIQUE KEY uq_member_login_id (login_id),
    CONSTRAINT ck_member_role   CHECK (role IN ('USER', 'DOCTOR', 'ADMIN')),
    CONSTRAINT ck_member_status CHECK (account_status IN ('ACTIVE', 'WITHDRAWN'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE department (
    department_id BIGINT      NOT NULL AUTO_INCREMENT,
    name          VARCHAR(50) NOT NULL,
    PRIMARY KEY (department_id),
    UNIQUE KEY uq_department_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE doctor (
    doctor_id     BIGINT      NOT NULL AUTO_INCREMENT,
    name          VARCHAR(50) NOT NULL,
    department_id BIGINT      NOT NULL,
    member_id     BIGINT      NULL,
    PRIMARY KEY (doctor_id),
    UNIQUE KEY uq_doctor_member (member_id),
    KEY ix_doctor_department (department_id),
    CONSTRAINT fk_doctor_department FOREIGN KEY (department_id) REFERENCES department (department_id),
    CONSTRAINT fk_doctor_member     FOREIGN KEY (member_id)     REFERENCES member (member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE time_slot (
    slot_id   BIGINT      NOT NULL AUTO_INCREMENT,
    doctor_id BIGINT      NOT NULL,
    start_at  DATETIME    NOT NULL,
    end_at    DATETIME    NOT NULL,
    status    VARCHAR(10) NOT NULL DEFAULT 'AVAILABLE',
    PRIMARY KEY (slot_id),
    UNIQUE KEY uq_slot_doctor_start (doctor_id, start_at),
    KEY ix_slot_start (start_at),
    CONSTRAINT fk_slot_doctor  FOREIGN KEY (doctor_id) REFERENCES doctor (doctor_id),
    CONSTRAINT ck_slot_time    CHECK (start_at < end_at),
    CONSTRAINT ck_slot_status  CHECK (status IN ('AVAILABLE', 'BOOKED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE reservation (
    reservation_id BIGINT      NOT NULL AUTO_INCREMENT,
    member_id      BIGINT      NOT NULL,
    slot_id        BIGINT      NOT NULL,
    status         VARCHAR(10) NOT NULL DEFAULT 'CONFIRMED',
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    canceled_at    DATETIME    NULL,
    -- 확정(CONFIRMED)일 때만 값이 생기는 컬럼에 UNIQUE → 같은 시간대 확정 예약 2건을 DB가 막는다
    active_slot    BIGINT GENERATED ALWAYS AS (IF(status = 'CONFIRMED', slot_id, NULL)) STORED,
    PRIMARY KEY (reservation_id),
    UNIQUE KEY uq_reservation_active_slot (active_slot),
    KEY ix_reservation_member (member_id),
    KEY ix_reservation_slot (slot_id),
    CONSTRAINT fk_reservation_member FOREIGN KEY (member_id) REFERENCES member (member_id),
    CONSTRAINT fk_reservation_slot   FOREIGN KEY (slot_id)   REFERENCES time_slot (slot_id),
    CONSTRAINT ck_reservation_status CHECK (status IN ('CONFIRMED', 'CANCELED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
