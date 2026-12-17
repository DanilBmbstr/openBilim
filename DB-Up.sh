#!/bin/bash

# 1. Создаем файл инициализации БД (таблицы + данные)
cat << 'EOF' > init.sql
-- ============================
-- 1. СОЗДАНИЕ ТАБЛИЦ
-- ============================
CREATE TABLE users (
    login VARCHAR(50) PRIMARY KEY,
    full_name VARCHAR(255),
    group_name VARCHAR(50),
    email VARCHAR(100),
    password VARCHAR(255),
    role VARCHAR(50)
);

CREATE TABLE tests (
    id VARCHAR(50) PRIMARY KEY,
    subject VARCHAR(255),
    name VARCHAR(255)
);

CREATE TABLE tasks (
    id SERIAL PRIMARY KEY,
    test_id VARCHAR(50) REFERENCES tests(id),
    task_type VARCHAR(20),
    question TEXT,
    right_answer TEXT,
    score NUMERIC(5,2)
);

CREATE TABLE task_options (
    id SERIAL PRIMARY KEY,
    task_id INTEGER REFERENCES tasks(id),
    option_text TEXT,
    is_correct BOOLEAN,
    order_idx INTEGER
);

-- ============================
-- 2. ЗАПОЛНЕНИЕ ДАННЫМИ
-- ============================

-- Пользователи
INSERT INTO users (login, full_name, group_name, email, password, role) VALUES
('Serj', 'Сергей Владимирович Коротков', 'БПО-29-02', '1@mail.ru', '123', 'STUDENT'),
('Andrew', 'Андрей Вячеславович Дворянцев', 'БПО-29-02', '2@mail.ru', 'aaa', 'STUDENT'),
('Ramil', 'Кунаев Рамиль Тарасович', 'БПО-29-02', '3@mail.ru', '000', 'STUDENT');

-- Тесты
INSERT INTO tests (id, subject, name) VALUES
('1', 'Subj', 'Name'),
('2', 'Java', 'Основы программирования Java');

-- Задания (Tasks)
-- Фиксируем ID, чтобы к ним можно было привязать варианты ответов
INSERT INTO tasks (id, test_id, task_type, question, right_answer, score) VALUES
-- Sample Test (ID: 1)
(1, '1', 'TEXT', 'Введите число 1', '1', 0.5),
(2, '1', 'SINGLE', 'Выбери вариант b', NULL, 1.0),
(3, '1', 'MULTIPLE', 'Выбери варианты a, b', NULL, 2.0),

-- Java Test (ID: 2)
(4, '2', 'TEXT', 'Введите имя создателя Java', 'Джеймс Гослинг', 0.5),
(5, '2', 'SINGLE', 'Какой модификатор доступа обеспечивает видимость внутри пакета и подклассов?', NULL, 1.0),
(6, '2', 'MULTIPLE', 'Какие из перечисленных являются типами ссылок в Java?', NULL, 2.0),
(7, '2', 'TEXT', 'Напишите результат: 5 / 2 в Java (целочисленное деление)', '2', 0.5),
(8, '2', 'SINGLE', 'Какой класс реализует интерфейс List и основан на динамическом массиве?', NULL, 1.0),
(9, '2', 'MULTIPLE', 'Какие классы являются изменяемыми (mutable) для работы со строками?', NULL, 2.0);

-- Восстанавливаем автоинкремент для sequence (поскольку мы вставляли ID вручную)
SELECT setval('tasks_id_seq', (SELECT MAX(id) FROM tasks));

-- Варианты ответов (Task Options)
INSERT INTO task_options (task_id, option_text, is_correct, order_idx) VALUES
-- К заданию 2 (Выбери вариант b, правильный индекс 1 -> 'b')
(2, 'a', false, 0),
(2, 'b', true, 1),
(2, 'c', false, 2),

-- К заданию 3 (Выбери варианты a, b, правильные 0, 1)
(3, 'a', true, 0),
(3, 'b', true, 1),
(3, 'c', false, 2),

-- К заданию 5 (Какой модификатор... правильный 2 -> 'protected')
(5, 'public', false, 0),
(5, 'private', false, 1),
(5, 'protected', true, 2),
(5, 'static', false, 3),

-- К заданию 6 (Типы ссылок в Java... правильные 0,1,2,3)
(6, 'class', true, 0),
(6, 'interface', true, 1),
(6, 'enum', true, 2),
(6, 'record', true, 3),

-- К заданию 8 (Какой класс реализует List... правильный 0 -> 'ArrayList')
(8, 'ArrayList', true, 0),
(8, 'LinkedList', false, 1),
(8, 'HashMap', false, 2),
(8, 'HashSet', false, 3),

-- К заданию 9 (Изменяемые строки... правильные 0,1 -> StringBuilder, StringBuffer)
(9, 'StringBuilder', true, 0),
(9, 'StringBuffer', true, 1),
(9, 'String', false, 2),
(9, 'Character', false, 3);

SELECT setval('task_options_id_seq', (SELECT MAX(id) FROM task_options));
EOF

# 2. Запускаем PostgreSQL в Docker
echo "Запуск контейнера PostgreSQL..."

docker run --name openbilim-db \
  -e POSTGRES_PASSWORD=password \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_DB=openbilim \
  -p 5432:5432 \
  -v "$(pwd)/init.sql:/docker-entrypoint-initdb.d/init.sql" \
  -d postgres:15-alpine

echo "✅ Контейнер openbilim-db успешно запущен на порту 5432."
echo "Учетные данные: User=postgres, Password=password, DB=openbilim"
echo "Инициализация таблиц и данных завершится в течение нескольких секунд."
