# avaliacao-service: avaliacao da qualidade do RAG com RAGAS (FastAPI).
# Fica em container proprio porque o RAGAS traz dependencias pesadas (datasets, langchain)
# que nao podem entrar no ia-service, que precisa continuar leve para o RNF01.
FROM python:3.12-slim
WORKDIR /app
ENV PYTHONUNBUFFERED=1 \
    AVALIACAO_DIR=/dados/experimentos

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app ./app

EXPOSE 8000

# Um worker so: a avaliacao roda em thread e o estado fica em disco (volume), nao em memoria.
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
