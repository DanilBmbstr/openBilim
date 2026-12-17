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

@app.get("/users")
async def get_all_users():
    try:
        conn = get_db_connection()
        cur = conn.cursor(cursor_factory=psycopg2.extras.DictCursor)
        cur.execute("SELECT id, full_name, group_name, email, role FROM auth_users")
        users = cur.fetchall()
        cur.close()
        conn.close()

        result = []
        for u in users:
            result.append({
                "userId": str(u['id']),
                "fio": u['full_name'],
                "group": u['group_name'],
                "email": u['email'],
                "login": u['email'], # На случай, если в Java ожидается поле login
                "role": u['role']
            })
        return result
    except Exception as e:
        return Response(content=str(e), status_code=500)

class ClaimsDTO(BaseModel):
    email: str
    role: str
    fio: str
    group: str
    userId: str

@app.post("/createToken")
async def create_token(claims: ClaimsDTO):
    try:
        payload = {
            "email": claims.email,
            "role": claims.role,
            "fio": claims.fio,
            "group": claims.group,
            "userId": claims.userId,
            "exp": datetime.datetime.utcnow() + datetime.timedelta(hours=24)
        }
        token = jwt.encode(payload, SECRET_KEY, algorithm="HS256")
        return Response(content=token, media_type="text/plain")
    except Exception as e:
        return Response(content=str(e), status_code=500)
