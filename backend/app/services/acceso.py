"""Servicios de acceso."""
from fastapi import HTTPException
from sqlalchemy import select
from sqlalchemy.orm import Session
from app.models import Cliente
from app.schemas import Acceso
from app.security import verify_password, token_for

def login(credentials: Acceso, db: Session):
    user=db.execute(select(Cliente).where(Cliente.correo==credentials.correo.strip().lower())).scalar_one_or_none()
    if not user or not user.activo or not verify_password(credentials.contrasena,user.hash_contrasena):
        raise HTTPException(401,'Correo o contraseña incorrectos')
    return {'access_token':token_for(user.id),'token_type':'bearer','cliente_id':user.id}
