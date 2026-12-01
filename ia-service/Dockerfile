# ia-service: classificacao por ML, busca RAG e (com outro comando) o worker de treinamento.
# A mesma imagem serve a API e o ml-worker: so muda o comando no docker-compose.
FROM python:3.12-slim
WORKDIR /app
ENV PYTHONUNBUFFERED=1 \
    MODEL_DIR=/models

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app ./app
COPY data ./data

# Pacote A (RF02): treina o modelo inicial no build, para a API subir ja com modelo pronto.
# (linha adicionada pelo Pacote A: RUN python -m app.classificacao.treino)

EXPOSE 8000

# Dois workers: o modelo e carregado uma vez por worker e a inferencia e rapida (RNF01).
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000", "--workers", "2"]
