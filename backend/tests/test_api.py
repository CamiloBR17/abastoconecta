from decimal import Decimal
import pytest
from sqlalchemy import create_engine,select
from sqlalchemy.orm import sessionmaker
from fastapi.testclient import TestClient
from app.database import Base,get_db
from app.main import app
from app.models import Cliente,Categoria,Producto
from app.security import hash_password

@pytest.fixture()
def setup(tmp_path):
    engine=create_engine('sqlite:///'+str(tmp_path/'test.db'),connect_args={'check_same_thread':False})
    Base.metadata.create_all(bind=engine)
    factory=sessionmaker(bind=engine,expire_on_commit=False)
    with factory() as db:
        db.add_all([Cliente(nombre='Ana',correo='ana@ejemplo.test',hash_contrasena=hash_password('Demo12345!')),
                    Cliente(nombre='Luis',correo='luis@ejemplo.test',hash_contrasena=hash_password('Demo12345!'))])
        db.add(Categoria(id=1,nombre='Refrescos'))
        db.add_all([Producto(id=1,categoria_id=1,nombre='Cola',marca='X',presentacion='Caja',precio=Decimal('20.50'),stock=5),
                    Producto(id=2,categoria_id=1,nombre='Agua',marca='X',presentacion='Caja',precio=Decimal('12.00'),stock=4)])
        db.commit()
    def override():
        with factory() as db:yield db
    app.dependency_overrides[get_db]=override
    with TestClient(app) as client:
        token_a=client.post('/api/v1/auth/login',json={'correo':'ana@ejemplo.test','contrasena':'Demo12345!'}).json()['access_token']
        token_b=client.post('/api/v1/auth/login',json={'correo':'luis@ejemplo.test','contrasena':'Demo12345!'}).json()['access_token']
        yield client,{'Authorization':'Bearer '+token_a},{'Authorization':'Bearer '+token_b},factory
    app.dependency_overrides.clear()
    engine.dispose()

def test_catalogo_y_404(setup):
    c,*_=setup
    assert c.get('/api/v1/categorias').status_code==200
    assert len(c.get('/api/v1/productos?categoria_id=1').json())==2
    assert c.get('/api/v1/productos/999').status_code==404

def test_autenticacion_incorrecta(setup):
    c,*_=setup
    assert c.post('/api/v1/auth/login',json={'correo':'ana@ejemplo.test','contrasena':'Mala'}).status_code==401
    assert c.get('/api/v1/pedidos/1').status_code==401

def test_creacion_idempotencia_y_precio_del_servidor(setup):
    c,a,_,_=setup
    headers={**a,'Idempotency-Key':'demo-id-uno'}
    body={'articulos':[{'producto_id':1,'cantidad':2}]}
    r=c.post('/api/v1/pedidos',json=body,headers=headers)
    assert r.status_code==201, r.text
    assert r.json()['total']=='41.00'
    assert c.get('/api/v1/productos/1').json()['stock']==3
    r2=c.post('/api/v1/pedidos',json=body,headers=headers)
    assert r2.status_code==201 and r2.json()['id']==r.json()['id']
    assert c.get('/api/v1/productos/1').json()['stock']==3
    conflict=c.post('/api/v1/pedidos',json={'articulos':[{'producto_id':1,'cantidad':1}]},headers=headers)
    assert conflict.status_code==409

def test_rollback_si_falta_stock(setup):
    c,a,_,_=setup
    before=c.get('/api/v1/productos/1').json()['stock']
    r=c.post('/api/v1/pedidos',json={'articulos':[{'producto_id':1,'cantidad':2},{'producto_id':2,'cantidad':99}]},
          headers={**a,'Idempotency-Key':'stock-demo-123'})
    assert r.status_code==409
    assert c.get('/api/v1/productos/1').json()['stock']==before

def test_modificar_cancelar_reponer_stock(setup):
    c,a,_,_=setup
    p=c.post('/api/v1/pedidos',json={'articulos':[{'producto_id':1,'cantidad':3}]},
          headers={**a,'Idempotency-Key':'cambiar-demo-123'}).json()
    assert c.get('/api/v1/productos/1').json()['stock']==2
    r=c.patch(f"/api/v1/pedidos/{p['id']}",json={'articulos':[{'producto_id':1,'cantidad':1}]},headers=a)
    assert r.status_code==200 and r.json()['total']=='20.50'
    assert c.get('/api/v1/productos/1').json()['stock']==4
    r=c.delete(f"/api/v1/pedidos/{p['id']}",headers=a)
    assert r.status_code==200 and r.json()['estado']=='CANCELADO'
    assert c.get('/api/v1/productos/1').json()['stock']==5
    assert c.delete(f"/api/v1/pedidos/{p['id']}",headers=a).status_code==409

def test_autorizacion_propietario_y_validacion_422(setup):
    c,a,b,_=setup
    r=c.post('/api/v1/pedidos',json={'articulos':[{'producto_id':1,'cantidad':1}]},
        headers={**a,'Idempotency-Key':'propietario-123'})
    ident=r.json()['id']
    assert c.get(f'/api/v1/pedidos/{ident}',headers=b).status_code==404
    assert c.patch(f'/api/v1/pedidos/{ident}',headers=b,json={'articulos':[{'producto_id':1,'cantidad':2}]}).status_code==404
    assert c.post('/api/v1/pedidos',json={'articulos':[{'producto_id':1,'cantidad':0}]},
            headers={**a,'Idempotency-Key':'invalida-123'}).status_code==422

def test_listado_solo_propietario(setup):
    c,a,b,_=setup
    r=c.post('/api/v1/pedidos',json={'articulos':[{'producto_id':1,'cantidad':1}]},headers={**a,'Idempotency-Key':'listar-demo-1'})
    assert r.status_code==201
    assert len(c.get('/api/v1/pedidos',headers=a).json())==1
    assert c.get('/api/v1/pedidos',headers=b).json()==[]

def test_articulos_repetidos_y_clave_ausente(setup):
    c,a,_,_=setup
    assert c.post('/api/v1/pedidos',headers=a,json={'articulos':[{'producto_id':1,'cantidad':1}]}).status_code==400
    assert c.post('/api/v1/pedidos',headers={**a,'Idempotency-Key':'duplicados-123'},json={'articulos':[{'producto_id':1,'cantidad':1},{'producto_id':1,'cantidad':2}]}).status_code==422
