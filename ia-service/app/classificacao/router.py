"""RF02/RNF01: classificacao do nivel de competencia por ML."""

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, Field

from app.classificacao import modelo

router = APIRouter(tags=["classificacao"])


class Perfil(BaseModel):
    meses_experiencia: int = Field(ge=0, le=600)
    cursos_concluidos: int = Field(ge=0, le=200)
    media_avaliacoes: float = Field(ge=0, le=10)
    horas_estudo_semana: int = Field(ge=0, le=100)
    conhece_rest: bool
    conhece_bd: bool


@router.post("/classificar")
def classificar(perfil: Perfil) -> dict:
    resultado = modelo.classificar(perfil.model_dump())
    if resultado is None:
        raise HTTPException(status_code=503, detail="Modelo ainda nao treinado.")
    return resultado


@router.get("/modelo")
def dados_do_modelo() -> dict:
    meta = modelo.metadados()
    if meta is None:
        raise HTTPException(status_code=404, detail="Modelo ainda nao treinado.")
    return meta
