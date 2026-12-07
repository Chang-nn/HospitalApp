-- 담당: 고영창 (공통) | 공통 계약 v2.0 11장 — 시험 데이터 (가상)
-- 계정 비밀번호는 docs/시험계정.md 참고 (여기에는 bcrypt 해시만 둔다)
-- 진료 일정(time_slot)은 날짜가 매번 달라지므로 init_db.py가 "오늘부터 2주"로 만든다

INSERT INTO department (department_id, name) VALUES
    (1, '내과'),
    (2, '이비인후과'),
    (3, '정형외과'),
    (4, '피부과'),
    (5, '소아청소년과');

INSERT INTO member (member_id, login_id, password_hash, role, account_status) VALUES
    (1, 'user01',      '$2b$10$KX0tzS9Tzw5Gn0J.iBqHRuL8s9vGPURytQTP3BjHGY7TyXhtwT5ku', 'USER',   'ACTIVE'),
    (2, 'user02',      '$2b$10$KX0tzS9Tzw5Gn0J.iBqHRuL8s9vGPURytQTP3BjHGY7TyXhtwT5ku', 'USER',   'ACTIVE'),
    (3, 'doctor01',    '$2b$10$KX0tzS9Tzw5Gn0J.iBqHRuL8s9vGPURytQTP3BjHGY7TyXhtwT5ku', 'DOCTOR', 'ACTIVE'),
    (4, 'doctor02',    '$2b$10$KX0tzS9Tzw5Gn0J.iBqHRuL8s9vGPURytQTP3BjHGY7TyXhtwT5ku', 'DOCTOR', 'ACTIVE'),
    (5, 'admin01',     '$2b$10$KX0tzS9Tzw5Gn0J.iBqHRuL8s9vGPURytQTP3BjHGY7TyXhtwT5ku', 'ADMIN',  'ACTIVE'),
    (6, 'withdrawn01', '$2b$10$KX0tzS9Tzw5Gn0J.iBqHRuL8s9vGPURytQTP3BjHGY7TyXhtwT5ku', 'USER',   'WITHDRAWN');

INSERT INTO doctor (doctor_id, name, department_id, member_id) VALUES
    (1,  '김하늘', 1, 3),
    (2,  '이바다', 1, 4),
    (3,  '박산들', 2, NULL),
    (4,  '최가람', 2, NULL),
    (5,  '정누리', 3, NULL),
    (6,  '강보라', 3, NULL),
    (7,  '조은솔', 4, NULL),
    (8,  '윤다온', 4, NULL),
    (9,  '장새봄', 5, NULL),
    (10, '임여름', 5, NULL);
