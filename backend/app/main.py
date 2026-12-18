"""Punto de entrada y composición de la API REST AbastoConecta."""
from contextlib import asynccontextmanager
from pathlib import Path
from fastapi import FastAPI
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles
from app.database import Base, engine
from app.routers import acceso, catalogo, pedidos

@asynccontextmanager
async def lifespan(app: FastAPI):
    Base.metadata.create_all(bind=engine)
    yield

app=FastAPI(title='AbastoConecta - API REST',version='0.2.0',description='Prototipo académico de preventa y pedidos.',lifespan=lifespan)

@app.get('/pruebas',include_in_schema=False)
def panel_pruebas():
    return FileResponse(Path(__file__).parent / 'static' / 'pruebas.html')

@app.get('/health',tags=['Estado'])
def health():return {'estado':'ok','nombre':'AbastoConecta'}

app.include_router(acceso.router)
app.include_router(catalogo.router)
app.include_router(pedidos.router)

# Fotografías locales del catálogo; no modifica el contrato REST.
app.mount("/media/productos", StaticFiles(directory=Path(__file__).parent / "static" / "productos"), name="fotos_productos")
