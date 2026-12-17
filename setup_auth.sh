#!/bin/bash

# Создаем директорию для сервиса
mkdir -p auth-service/db-init
cd auth-service

# 1. Создаем requirements.txt
cat << 'EOF' > requirements.txt
fastapi
uvicorn
psycopg2-binary
PyJWT
pydantic
EOF

# 2. Создаем main.py (Код микросервиса)
cat << 'EOF' > main.py
from fastapi import FastAPI, Request, Response
from pydantic import BaseModel
import psycopg2
import psycopg2.extras
import hashlib
import jwt
import os
import datetime
import json

app = FastAPI()

# Секретный ключ для JWT. Должен быть сложным в реальной среде.
SECRET_KEY = "openbilim_secret_key"

class LoginDTO(BaseModel):
    login: str
    password: str

def get_db_connection():
    return psycopg2.connect(
        dbname=os.getenv("POSTGRES_DB", "auth_db"),
        user=os.getenv("POSTGRES_USER", "postgres"),
        password=os.getenv("POSTGRES_PASSWORD", "password"),
        host=os.getenv("DB_HOST", "db-auth"),
        port="5432"
    )

def hash_password(password: str, salt: str) -> str:
    # Имитация логики Java: Hash.hashString(Hash.hashString(login.password, "SHA-256") + salt, "SHA-256")
    first_hash = hashlib.sha256(password.encode('utf-8')).hexdigest()
    return hashlib.sha256((first_hash + salt).encode('utf-8')).hexdigest()

@app.post("/auth")
async def auth(login_dto: LoginDTO):
    try:
        conn = get_db_connection()
        cur = conn.cursor(cursor_factory=psycopg2.extras.DictCursor)
        cur.execute("SELECT * FROM auth_users WHERE email = %s", (login_dto.login,))
        user = cur.fetchone()
        cur.close()
        conn.close()

        if user:
            # Проверяем хэш
            if user['password_hash'] == hash_password(login_dto.password, user['password_salt']):
                payload = {
                    "email": user['email'],
                    "role": user['role'],
                    "fio": user['full_name'],
                    "group": user['group_name'],
                    "userId": user['id'],
                    "exp": datetime.datetime.utcnow() + datetime.timedelta(hours=24) # Токен на 24 часа
                }
                token = jwt.encode(payload, SECRET_KEY, algorithm="HS256")
                return Response(content=token, media_type="text/plain")

        return Response(content="Error: User not found or wrong password", media_type="text/plain")
    except Exception as e:
        return Response(content=f"Server Error: {str(e)}", status_code=500)

@app.post("/validate")
async def validate(request: Request):
    # Spark передает токен в body как строку
    token = (await request.body()).decode('utf-8').strip()
    try:
        jwt.decode(token, SECRET_KEY, algorithms=["HS256"])
        return Response(content="true", media_type="text/plain")
    except jwt.ExpiredSignatureError:
        return Response(content="false", media_type="text/plain")
    except jwt.InvalidTokenError:
        return Response(content="false", media_type="text/plain")

@app.post("/getUserData")
async def get_user_data(request: Request):
    token = (await request.body()).decode('utf-8').strip()
    try:
        payload = jwt.decode(token, SECRET_KEY, algorithms=["HS256"])
        return Response(content=json.dumps(payload), media_type="application/json")
    except Exception:
        return Response(content="{}", media_type="application/json")
EOF

# 3. Создаем Dockerfile для Python
cat << 'EOF' > Dockerfile
FROM python:3.10-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY main.py .
EXPOSE 8000
CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000"]
EOF

# 4. Создаем скрипт инициализации БД (Таблицы + Данные + Хэши)
cat << 'EOF' > db-init/init.sql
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
EOF

# 5. Создаем docker-compose.yml
cat << 'EOF' > docker-compose.yml
version: '3.8'

services:
  db-auth:
    image: postgres:15-alpine
    environment:
      POSTGRES_DB: auth_db
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: password
    ports:
      - "5433:5432" # Открываем на 5433, чтобы не конфликтовать с основной БД, если она есть
    volumes:
      - ./db-init:/docker-entrypoint-initdb.d
    networks:
      - auth-network

  auth-service:
    build: .
    ports:
      - "8000:8000"
    environment:
      DB_HOST: db-auth
      POSTGRES_DB: auth_db
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: password
    depends_on:
      - db-auth
    networks:
      - auth-network

networks:
  auth-network:
    driver: bridge
EOF

echo "✅ Сервис авторизации сгенерирован!"
echo "Для запуска выполните:"
echo "cd auth-service && docker-compose up -d --build"