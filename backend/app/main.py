"""API académica AbastoConecta. Rutas y reglas de negocio REST."""
import hashlib, json
from contextlib import asynccontextmanager
from decimal import Decimal
from pathlib import Path
from fastapi.responses import FileResponse
from typing import Annotated
from fastapi import FastAPI, HTTPException, Depends, Header, Query, status
from pydantic import BaseModel, Field, model_validator
from sqlalchemy import delete, select, update
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session
from app.database import Base, engine, get_db
from app.models import Cliente, Categoria, Producto, Pedido, DetallePedido
from app.security import current_user, verify_password, token_for

@asynccontextmanager
async def lifespan(app: FastAPI):
    Base.metadata.create_all(bind=engine)
    yield

app=FastAPI(title='AbastoConecta - API REST',version='0.2.0',description='Prototipo académico de preventa y pedidos.',lifespan=lifespan)

class Acceso(BaseModel):
    correo: str
    contrasena: str

class Linea(BaseModel):
    producto_id: int = Field(gt=0)
    cantidad: int = Field(gt=0,le=10000)

class PedidoDatos(BaseModel):
    articulos: list[Linea] = Field(min_length=1,max_length=50)
    @model_validator(mode='after')
    def articulos_unicos(self):
        ids=[a.producto_id for a in self.articulos]
        if len(ids)!=len(set(ids)):
            raise ValueError('No repitas un producto en el mismo pedido')
        return self

class PedidoCambios(BaseModel):
    articulos: list[Linea] = Field(min_length=1,max_length=50)
    @model_validator(mode='after')
    def articulos_unicos(self):
        ids=[a.producto_id for a in self.articulos]
        if len(ids)!=len(set(ids)):
            raise ValueError('No repitas un producto en el mismo pedido')
        return self

def producto_dict(p:Producto):
    return {'id':p.id,'categoria_id':p.categoria_id,'nombre':p.nombre,'marca':p.marca,'imagen_url':p.imagen_url,'presentacion':p.presentacion,'precio':str(p.precio),'stock':p.stock}

def pedido_dict(db:Session,order:Pedido):
    rows=db.execute(select(DetallePedido).where(DetallePedido.pedido_id==order.id).order_by(DetallePedido.id)).scalars().all()
    return {'id':order.id,'cliente_id':order.cliente_id,'estado':order.estado,'total':str(order.total),
      'fecha':order.fecha.isoformat() if order.fecha else None,
      'articulos':[{'producto_id':a.producto_id,'cantidad':a.cantidad,'precio_unitario':str(a.precio_unitario)} for a in rows]}

def fingerprint(lines:list[Linea])->str:
    normalized=sorted([(l.producto_id,l.cantidad) for l in lines])
    return hashlib.sha256(json.dumps(normalized,separators=(',',':')).encode()).hexdigest()

def one_of_my_orders(db:Session,user:Cliente,ident:int,lock:bool=False)->Pedido:
    stmt=select(Pedido).where(Pedido.id==ident,Pedido.cliente_id==user.id)
    # PostgreSQL serializa las modificaciones del mismo pedido.
    if lock: stmt=stmt.with_for_update()
    order=db.execute(stmt).scalar_one_or_none()
    if order is None:raise HTTPException(404,'Pedido no encontrado')
    return order

def change_stock(db:Session,product_id:int,delta:int)->Producto:
    product=db.get(Producto,product_id)
    if not product or not product.activo:raise HTTPException(404,f'Producto {product_id} no encontrado')
    if delta>0:
        result=db.execute(update(Producto).where(Producto.id==product_id,Producto.stock>=delta)
            .values(stock=Producto.stock-delta))
        if result.rowcount!=1:raise HTTPException(409,f'Existencias insuficientes para producto {product_id}')
    elif delta<0:
        db.execute(update(Producto).where(Producto.id==product_id).values(stock=Producto.stock+(-delta)))
    return product

@app.get('/pruebas',include_in_schema=False)
def panel_pruebas():
    return FileResponse(Path(__file__).parent / 'static' / 'pruebas.html')

@app.get('/health',tags=['Estado'])
def health():return {'estado':'ok','nombre':'AbastoConecta'}

@app.post('/api/v1/auth/login',tags=['Acceso'])
def login(credentials:Acceso,db:Session=Depends(get_db)):
    user=db.execute(select(Cliente).where(Cliente.correo==credentials.correo.strip().lower())).scalar_one_or_none()
    if not user or not user.activo or not verify_password(credentials.contrasena,user.hash_contrasena):
        raise HTTPException(401,'Correo o contraseña incorrectos')
    return {'access_token':token_for(user.id),'token_type':'bearer','cliente_id':user.id}

@app.get('/api/v1/categorias',tags=['Catálogo'])
def categorias(db:Session=Depends(get_db)):
    records=db.execute(select(Categoria).where(Categoria.activa==True).order_by(Categoria.id)).scalars().all()
    return [{'id':c.id,'nombre':c.nombre} for c in records]

@app.get('/api/v1/productos',tags=['Catálogo'])
def productos(categoria_id:int|None=Query(None,gt=0),limite:int=Query(50,ge=1,le=100),
             offset:int=Query(0,ge=0),db:Session=Depends(get_db)):
    stmt=select(Producto).where(Producto.activo==True)
    if categoria_id is not None:stmt=stmt.where(Producto.categoria_id==categoria_id)
    rows=db.execute(stmt.order_by(Producto.id).offset(offset).limit(limite)).scalars().all()
    return [producto_dict(p) for p in rows]

@app.get('/api/v1/productos/{ident}',tags=['Catálogo'])
def detalle_producto(ident:int,db:Session=Depends(get_db)):
    p=db.get(Producto,ident)
    if not p or not p.activo:raise HTTPException(404,'Producto no encontrado')
    return producto_dict(p)

@app.post('/api/v1/pedidos',status_code=201,tags=['Pedidos'])
def crear_pedido(payload:PedidoDatos,db:Session=Depends(get_db),user:Cliente=Depends(current_user),
         idempotency_key:Annotated[str|None,Header(alias='Idempotency-Key')]=None):
    if not idempotency_key or not (8<=len(idempotency_key)<=100):
        raise HTTPException(400,'Enviar Idempotency-Key de 8 a 100 caracteres')
    # Serializa confirmaciones del mismo cliente en PostgreSQL.
    db.execute(select(Cliente.id).where(Cliente.id==user.id).with_for_update()).scalar_one()
    fp=fingerprint(payload.articulos)
    existing=db.execute(select(Pedido).where(Pedido.cliente_id==user.id,Pedido.clave_idempotencia==idempotency_key)).scalar_one_or_none()
    if existing:
        if existing.huella_solicitud!=fp:raise HTTPException(409,'Clave de idempotencia reutilizada para datos diferentes')
        return pedido_dict(db,existing)
    try:
        lines=[];total=Decimal('0.00')
        for item in sorted(payload.articulos,key=lambda a:a.producto_id):
            p=change_stock(db,item.producto_id,item.cantidad)
            price=Decimal(p.precio)
            lines.append(DetallePedido(producto_id=p.id,cantidad=item.cantidad,precio_unitario=price))
            total+=price*item.cantidad
        order=Pedido(cliente_id=user.id,estado='CONFIRMADO',total=total,clave_idempotencia=idempotency_key,huella_solicitud=fp)
        db.add(order);db.flush()
        for l in lines:l.pedido_id=order.id;db.add(l)
        db.commit()
        return pedido_dict(db,order)
    except IntegrityError:
        db.rollback()
        found=db.execute(select(Pedido).where(Pedido.cliente_id==user.id,Pedido.clave_idempotencia==idempotency_key)).scalar_one_or_none()
        if found and found.huella_solicitud==fp:return pedido_dict(db,found)
        raise HTTPException(409,'Conflicto al registrar el pedido')
    except Exception:
        db.rollback();raise

@app.get('/api/v1/pedidos',tags=['Pedidos'])
def listar_pedidos(db:Session=Depends(get_db),user:Cliente=Depends(current_user)):
    orders=db.execute(select(Pedido).where(Pedido.cliente_id==user.id).order_by(Pedido.id.desc())).scalars().all()
    return [pedido_dict(db,p) for p in orders]

@app.get('/api/v1/pedidos/{ident}',tags=['Pedidos'])
def consultar_pedido(ident:int,db:Session=Depends(get_db),user:Cliente=Depends(current_user)):
    return pedido_dict(db,one_of_my_orders(db,user,ident))

@app.patch('/api/v1/pedidos/{ident}',tags=['Pedidos'])
def modificar_pedido(ident:int,payload:PedidoCambios,db:Session=Depends(get_db),user:Cliente=Depends(current_user)):
    order=one_of_my_orders(db,user,ident,lock=True)
    if order.estado!='CONFIRMADO':raise HTTPException(409,'El pedido ya no admite modificaciones')
    old={d.producto_id:d.cantidad for d in db.execute(select(DetallePedido).where(DetallePedido.pedido_id==ident)).scalars().all()}
    new={d.producto_id:d.cantidad for d in payload.articulos}
    try:
        prices={}
        for id_producto in sorted(set(old)|set(new)):
            prices[id_producto]=change_stock(db,id_producto,new.get(id_producto,0)-old.get(id_producto,0)).precio
        db.execute(delete(DetallePedido).where(DetallePedido.pedido_id==ident))
        total=Decimal('0.00')
        for item in sorted(payload.articulos,key=lambda a:a.producto_id):
            price=Decimal(prices[item.producto_id]);total+=price*item.cantidad
            db.add(DetallePedido(pedido_id=ident,producto_id=item.producto_id,cantidad=item.cantidad,precio_unitario=price))
        order.total=total
        db.commit()
        return pedido_dict(db,order)
    except Exception:
        db.rollback();raise

@app.delete('/api/v1/pedidos/{ident}',tags=['Pedidos'])
def cancelar_pedido(ident:int,db:Session=Depends(get_db),user:Cliente=Depends(current_user)):
    order=one_of_my_orders(db,user,ident,lock=True)
    if order.estado!='CONFIRMADO':raise HTTPException(409,'El pedido ya no admite cancelación')
    try:
        for line in db.execute(select(DetallePedido).where(DetallePedido.pedido_id==ident).order_by(DetallePedido.producto_id)).scalars().all():
            change_stock(db,line.producto_id,-line.cantidad)
        order.estado='CANCELADO'
        db.commit()
        return pedido_dict(db,order)
    except Exception:
        db.rollback();raise
