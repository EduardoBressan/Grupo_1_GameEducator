"""Pacote C (RF03/RNF04): busca nos documentos institucionais para o RAG. Implementado no Pacote C."""

from fastapi import APIRouter

router = APIRouter(prefix="/rag", tags=["rag"])
