CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE auth_users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name VARCHAR(255),
    group_name VARCHAR(50),
    email VARCHAR(100) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    password_salt VARCHAR(50) NOT NULL,
    role VARCHAR(50)
);

-- Функция для вычисления двойного SHA-256 (как в Java) на стороне базы данных
CREATE OR REPLACE FUNCTION generate_java_hash(pwd TEXT, salt TEXT) RETURNS TEXT AS $$
BEGIN
    RETURN encode(digest(encode(digest(pwd, 'sha256'), 'hex') || salt, 'sha256'), 'hex');
END;
$$ LANGUAGE plpgsql;

-- Добавляем пользователей
INSERT INTO auth_users (id, full_name, group_name, email, password_hash, password_salt, role) VALUES
(gen_random_uuid(), 'Сергей Владимирович Коротков', 'БПО-29-02', '1@mail.ru', generate_java_hash('123', 'salt1'), 'salt1', 'STUDENT'),
(gen_random_uuid(), 'Андрей Вячеславович Дворянцев', 'БПО-29-02', '2@mail.ru', generate_java_hash('aaa', 'salt2'), 'salt2', 'STUDENT'),
(gen_random_uuid(), 'Кунаев Рамиль Тарасович', 'БПО-29-02', '3@mail.ru', generate_java_hash('000', 'salt3'), 'salt3', 'STUDENT');
