"""RF03/RNF04: recuperacao (o 'R' do RAG). So busca; quem GERA o texto e o agent-service (Spring AI)."""

from fastapi import APIRouter, Query

from app.rag import corpus

router = APIRouter(prefix="/rag", tags=["rag"])


@router.get("/search")
def buscar(q: str = Query(min_length=2, max_length=500), k: int = Query(default=4, ge=1, le=10)) -> dict:
    return {"consulta": q, "resultados": corpus.indice().buscar(q, k)}


@router.get("/documentos")
def documentos() -> dict:
    nomes = sorted({t.documento for t in corpus.indice().trechos})
    return {"documentos": nomes, "trechos": len(corpus.indice().trechos)}
