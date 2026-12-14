"""Servicios de catalogo."""
from fastapi import HTTPException
from sqlalchemy import select
from sqlalchemy.orm import Session
from app.models import Categoria, Producto

def producto_dict(p:Producto):
    return {'id':p.id,'categoria_id':p.categoria_id,'nombre':p.nombre,'marca':p.marca,'imagen_url':p.imagen_url,'presentacion':p.presentacion,'precio':str(p.precio),'stock':p.stock}

def categorias(db: Session):
    records=db.execute(select(Categoria).where(Categoria.activa==True).order_by(Categoria.id)).scalars().all()
    return [{'id':c.id,'nombre':c.nombre} for c in records]

def productos(categoria_id: int | None, limite: int, offset: int, db: Session):
    stmt=select(Producto).where(Producto.activo==True)
    if categoria_id is not None:stmt=stmt.where(Producto.categoria_id==categoria_id)
    rows=db.execute(stmt.order_by(Producto.id).offset(offset).limit(limite)).scalars().all()
    return [producto_dict(p) for p in rows]

def detalle_producto(ident: int, db: Session):
    p=db.get(Producto,ident)
    if not p or not p.activo:raise HTTPException(404,'Producto no encontrado')
    return producto_dict(p)
