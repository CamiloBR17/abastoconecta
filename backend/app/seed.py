"""Datos ficticios de demostración. No utilizar credenciales de prueba en producción."""
from decimal import Decimal
from sqlalchemy import select
from app.database import Base,engine,SessionLocal
from app.models import Cliente,Categoria,Producto
from app.security import hash_password

def seed():
    Base.metadata.create_all(bind=engine)
    with SessionLocal() as db:
        if db.execute(select(Cliente).limit(1)).scalar_one_or_none():
            print('Ya existen clientes; no se duplican datos.')
            return
        users=[Cliente(nombre='Ana Cliente',correo='ana@ejemplo.test',hash_contrasena=hash_password('Demo12345!')),
               Cliente(nombre='Luis Cliente',correo='luis@ejemplo.test',hash_contrasena=hash_password('Demo12345!'))]
        db.add_all(users)
        categorias=[Categoria(nombre=n) for n in ['Refrescos','Lácteos','Limpieza','Abarrotes']]
        db.add_all(categorias);db.flush()
        productos=[
            Producto(categoria_id=categorias[0].id,nombre='Refresco de cola',marca='Marca Demo',presentacion='Caja 12 piezas',precio=Decimal('189.90'),stock=12),
            Producto(categoria_id=categorias[1].id,nombre='Leche entera',marca='Marca Demo',presentacion='Caja 12 litros',precio=Decimal('289.50'),stock=8),
            Producto(categoria_id=categorias[2].id,nombre='Detergente',marca='Marca Demo',presentacion='Bolsa 1 kg',precio=Decimal('37.90'),stock=15),
            Producto(categoria_id=categorias[3].id,nombre='Arroz',marca='Marca Demo',presentacion='Bolsa 1 kg',precio=Decimal('29.80'),stock=20),
        ]
        db.add_all(productos);db.commit()
        print('Datos de demostración creados. Usuarios: ana@ejemplo.test y luis@ejemplo.test; contraseña: Demo12345!')

if __name__=='__main__':seed()
