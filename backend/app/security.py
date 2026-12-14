"""Autenticación de demostración: PBKDF2-HMAC y JWT; secretos por entorno."""
import os, base64, hmac, hashlib
from datetime import datetime, timedelta, timezone
import jwt
from fastapi import Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.orm import Session
from app.database import get_db
from app.models import Cliente

SECRET_KEY = os.getenv("ABASTOCONECTA_SECRET_KEY", "")

if len(SECRET_KEY) < 32:
    raise RuntimeError(
        "ABASTOCONECTA_SECRET_KEY debe contener "
        "al menos 32 caracteres."
    )
ALGORITHM='HS256'
auth_scheme=HTTPBearer(auto_error=False)

def hash_password(password: str) -> str:
    salt=os.urandom(16); rounds=600_000
    digest=hashlib.pbkdf2_hmac('sha256',password.encode(),salt,rounds)
    return f'pbkdf2_sha256${rounds}${base64.urlsafe_b64encode(salt).decode()}${base64.urlsafe_b64encode(digest).decode()}'

def verify_password(password:str,encoded:str)->bool:
    try:
        method,rounds_str,salt_b64,digest_b64=encoded.split('$')
        if method!='pbkdf2_sha256':return False
        salt=base64.urlsafe_b64decode(salt_b64)
        want=base64.urlsafe_b64decode(digest_b64)
        actual=hashlib.pbkdf2_hmac('sha256',password.encode(),salt,int(rounds_str))
        return hmac.compare_digest(actual,want)
    except (ValueError,TypeError):return False

def token_for(user_id:int)->str:
    now=datetime.now(timezone.utc)
    return jwt.encode({'sub':str(user_id),'iat':now,'exp':now+timedelta(hours=2)},SECRET_KEY,algorithm=ALGORITHM)

def current_user(credentials: HTTPAuthorizationCredentials|None=Depends(auth_scheme),db:Session=Depends(get_db))->Cliente:
    if credentials is None:
        raise HTTPException(status_code=401,detail='Se requiere token de acceso',headers={'WWW-Authenticate':'Bearer'})
    try:
        payload=jwt.decode(credentials.credentials,SECRET_KEY,algorithms=[ALGORITHM])
        ident=int(payload['sub'])
    except (jwt.PyJWTError,KeyError,ValueError,TypeError):
        raise HTTPException(status_code=401,detail='Token inválido o vencido')
    user=db.get(Cliente,ident)
    if not user or not user.activo:raise HTTPException(status_code=401,detail='Cuenta no disponible')
    return user
