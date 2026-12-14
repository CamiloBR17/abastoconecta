"""Rutas HTTP de acceso."""
from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session
from app.database import get_db
from app.schemas import Acceso
from app.services import acceso as service

router = APIRouter()

@router.post('/api/v1/auth/login',tags=['Acceso'])
def login(credentials:Acceso,db:Session=Depends(get_db)):
    return service.login(credentials, db)
