#!/bin/bash

# Создаем папку для сервиса
mkdir -p llm-service
cd llm-service

# 1. Создаем Modelfile (инструкция для сборки кастомной LLM)
cat << 'EOF' > Modelfile
FROM qwen2.5:3b

# Устанавливаем температуру ниже, чтобы ответы были более четкими и менее "фантазийными"
PARAMETER temperature 0.3

# Зашиваем наш системный промпт
SYSTEM """
Ты — опытный преподаватель-наставник. Тебе передаются результаты тестов ученика. Проанализируй их и дай краткий, мотивирующий совет (не более 20-30 слов), указав, какие конкретно темы или навыки ему нужно подтянуть. Обращайся к ученику напрямую на "ты". Пиши только сам совет без приветствий, лишних вступлений и воды.
"""
EOF

# 2. Создаем docker-compose.yml
cat << 'EOF' > docker-compose.yml
version: '3.8'

services:
  ollama:
    image: ollama/ollama:latest
    container_name: openbilim-llm
    ports:
      - "11434:11434"
    volumes:
      - ollama_data:/root/.ollama
    restart: always

volumes:
  ollama_data:
EOF

# 3. Запускаем контейнер
echo "🚀 Запускаем контейнер Ollama..."
docker compose up -d

# Ждем, пока API Ollama поднимется
echo "⏳ Ожидаем запуска API (это может занять несколько секунд)..."
until curl -s http://localhost:11434/api/tags > /dev/null; do
    sleep 2
done

# 4. Скачиваем базовую модель и создаем нашу кастомную
echo "📦 Скачиваем базовую модель Qwen 2.5 (3B). Это займет пару минут в зависимости от интернета..."
docker exec -it openbilim-llm ollama pull qwen2.5:3b

echo "🛠️ Создаем кастомную модель 'student-advisor' с вшитым промптом..."
# Копируем Modelfile внутрь контейнера
docker cp Modelfile openbilim-llm:/Modelfile
# Собираем модель
docker exec -it openbilim-llm ollama create student-advisor -f /Modelfile

echo "✅ Готово! LLM сервис доступен на порту 11434."
echo "Имя вашей модели для API-запросов: student-advisor"