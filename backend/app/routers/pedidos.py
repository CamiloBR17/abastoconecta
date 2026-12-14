"""Rutas HTTP de pedidos."""
from typing import Annotated
from fastapi import APIRouter, Depends, Header
from sqlalchemy.orm import Session
from app.database import get_db
from app.models import Cliente
from app.schemas import PedidoDatos, PedidoCambios
from app.security import current_user
from app.services import pedidos as service

router = APIRouter()

@router.post('/api/v1/pedidos',status_code=201,tags=['Pedidos'])
def crear_pedido(payload:PedidoDatos,db:Session=Depends(get_db),user:Cliente=Depends(current_user),
         idempotency_key:Annotated[str|None,Header(alias='Idempotency-Key')]=None):
    return service.crear_pedido(payload, db, user, idempotency_key)

@router.get('/api/v1/pedidos',tags=['Pedidos'])
def listar_pedidos(db:Session=Depends(get_db),user:Cliente=Depends(current_user)):
    return service.listar_pedidos(db, user)

@router.get('/api/v1/pedidos/{ident}',tags=['Pedidos'])
def consultar_pedido(ident:int,db:Session=Depends(get_db),user:Cliente=Depends(current_user)):
    return service.consultar_pedido(ident, db, user)

@router.patch('/api/v1/pedidos/{ident}',tags=['Pedidos'])
def modificar_pedido(ident:int,payload:PedidoCambios,db:Session=Depends(get_db),user:Cliente=Depends(current_user)):
    return service.modificar_pedido(ident, payload, db, user)

@router.delete('/api/v1/pedidos/{ident}',tags=['Pedidos'])
def cancelar_pedido(ident:int,db:Session=Depends(get_db),user:Cliente=Depends(current_user)):
    return service.cancelar_pedido(ident, db, user)
