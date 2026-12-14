"""Rutas HTTP de catalogo."""
from fastapi import APIRouter, Depends, Query
from sqlalchemy.orm import Session
from app.database import get_db
from app.services import catalogo as service

router = APIRouter()

@router.get('/api/v1/categorias',tags=['Catálogo'])
def categorias(db:Session=Depends(get_db)):
    return service.categorias(db)

@router.get('/api/v1/productos',tags=['Catálogo'])
def productos(categoria_id:int|None=Query(None,gt=0),limite:int=Query(50,ge=1,le=100),
             offset:int=Query(0,ge=0),db:Session=Depends(get_db)):
    return service.productos(categoria_id, limite, offset, db)

@router.get('/api/v1/productos/{ident}',tags=['Catálogo'])
def detalle_producto(ident:int,db:Session=Depends(get_db)):
    return service.detalle_producto(ident, db)
