"""Amplía el catálogo demo a 30 productos sin alterar pedidos ni stock existente.
Desde backend: python ampliar_catalogo.py [--aplicar]
Sin --aplicar: simula la operación y revierte la transacción.
Los precios, existencias y presentaciones son datos de demostración.
"""
import argparse
from collections import Counter
from decimal import Decimal
from sqlalchemy import select, text
from app.database import engine, SessionLocal
from app.models import Categoria, Producto

# Los cuatro productos originales se conservan íntegros.
ORIGINALES = {
    1: ('Refresco de cola', 1), 2: ('Leche entera', 2),
    3: ('Detergente', 3), 4: ('Arroz', 4),
}
NOMBRES = ('Bebidas', 'Lácteos', 'Limpieza', 'Abarrotes',
           'Botanas y dulces', 'Higiene personal')
# categoría, producto, marca, presentación demo, precio MXN demo, stock inicial
NUEVOS = (
    ('Bebidas', 'Agua natural', 'Bonafont', 'Botella 1 L', '14.50', 48),
    ('Bebidas', 'Refresco de limón', 'Sprite', 'Botella 600 mL', '18.90', 36),
    ('Bebidas', 'Refresco de naranja', 'Fanta', 'Botella 600 mL', '18.90', 30),
    ('Bebidas', 'Néctar de mango', 'Jumex', 'Envase 1 L', '27.50', 24),
    ('Lácteos', 'Leche deslactosada', 'Lala', 'Envase 1 L', '29.90', 36),
    ('Lácteos', 'Leche evaporada', 'Carnation', 'Lata 360 g', '24.50', 24),
    ('Lácteos', 'Leche condensada', 'La Lechera', 'Lata 387 g', '32.90', 24),
    ('Lácteos', 'Media crema', 'Nestlé', 'Lata 225 g', '19.90', 30),
    ('Limpieza', 'Limpiador multiusos', 'Fabuloso', 'Botella 1 L', '28.90', 24),
    ('Limpieza', 'Cloro doméstico', 'Cloralex', 'Botella 950 mL', '20.50', 30),
    ('Limpieza', 'Lavatrastes líquido', 'Axion', 'Botella 750 mL', '36.90', 20),
    ('Limpieza', 'Suavizante de telas', 'Suavitel', 'Botella 850 mL', '32.50', 24),
    ('Abarrotes', 'Frijol negro', 'Verde Valle', 'Bolsa 1 kg', '46.90', 36),
    ('Abarrotes', 'Aceite vegetal', 'Nutrioli', 'Botella 850 mL', '42.90', 30),
    ('Abarrotes', 'Espagueti', 'La Moderna', 'Bolsa 200 g', '10.90', 60),
    ('Abarrotes', 'Atún en agua', 'Dolores', 'Lata 140 g', '21.90', 48),
    ('Botanas y dulces', 'Papas saladas', 'Sabritas', 'Bolsa 45 g', '18.50', 40),
    ('Botanas y dulces', 'Totopos sabor nacho', 'Doritos', 'Bolsa 58 g', '18.90', 40),
    ('Botanas y dulces', 'Galletas de chocolate', 'Oreo', 'Paquete 114 g', '21.50', 36),
    ('Botanas y dulces', 'Chocolate con cacahuate', 'Snickers', 'Barra 52 g', '19.90', 36),
    ('Botanas y dulces', 'Galletas Marías', 'Gamesa', 'Paquete 170 g', '17.90', 42),
    ('Higiene personal', 'Jabón de tocador', 'Dove', 'Barra 90 g', '24.90', 30),
    ('Higiene personal', 'Pasta dental', 'Colgate', 'Tubo 100 mL', '35.90', 24),
    ('Higiene personal', 'Champú anticaspa', 'Head & Shoulders', 'Botella 375 mL', '79.90', 18),
    ('Higiene personal', 'Desodorante aerosol', 'Rexona', 'Envase 150 mL', '49.90', 24),
    ('Higiene personal', 'Jabón antibacterial', 'Escudo', 'Barra 100 g', '18.90', 36),
)


def ampliar(db):
    """Ejecuta cambios dentro de la transacción del llamador; no hace commit."""
    if db.get_bind().dialect.name == 'postgresql':
        # Serializa ejecuciones simultáneas de este importador.
        db.execute(text('SELECT pg_advisory_xact_lock(78110426)'))
    categorias = {c.nombre: c for c in db.scalars(select(Categoria))}
    for pid, (nombre, cid) in ORIGINALES.items():
        p = db.get(Producto, pid)
        if p is None or p.nombre != nombre or p.categoria_id != cid or not p.activo:
            raise ValueError(f'Producto base {pid} no coincide con el catálogo esperado.')
    for cid, nombres_validos in {1: ('Refrescos', 'Bebidas'), 2: ('Lácteos',),
                                3: ('Limpieza',), 4: ('Abarrotes',)}.items():
        c = db.get(Categoria, cid)
        if c is None or c.nombre not in nombres_validos or not c.activa:
            raise ValueError(f'Categoría base {cid} no coincide con el catálogo esperado.')
    if 'Refrescos' in categorias:
        if 'Bebidas' in categorias:
            raise ValueError('Existen Refrescos y Bebidas por separado; revisar antes de continuar.')
        c = categorias.pop('Refrescos')
        c.nombre = 'Bebidas'
        categorias['Bebidas'] = c
    for nombre in NOMBRES:
        if nombre not in categorias:
            c = Categoria(nombre=nombre, activa=True)
            db.add(c)
            categorias[nombre] = c
        elif not categorias[nombre].activa:
            raise ValueError(f'Categoría inactiva: {nombre}')
    db.flush()
    existentes = {}
    for p in db.scalars(select(Producto)):
        clave = (p.categoria_id, p.nombre, p.marca)
        if clave in existentes:
            raise ValueError(f'Producto duplicado previamente: {p.nombre}')
        existentes[clave] = p
    nuevos = 0
    for categoria, nombre, marca, presentacion, precio, stock in NUEVOS:
        cid = categorias[categoria].id
        clave = (cid, nombre, marca)
        if clave in existentes:
            if not existentes[clave].activo:
                raise ValueError(f'Producto inactivo: {nombre}')
            continue  # No restaura stock ni modifica precio, imagen o presentación.
        p = Producto(categoria_id=cid, nombre=nombre, marca=marca,
                     presentacion=presentacion, precio=Decimal(precio),
                     stock=stock, imagen_url='', activo=True)
        db.add(p)
        existentes[clave] = p
        nuevos += 1
    db.flush()
    activas = list(db.scalars(select(Categoria).where(Categoria.activa.is_(True))))
    conteo = Counter(p.categoria_id for p in db.scalars(
        select(Producto).where(Producto.activo.is_(True))))
    resumen = {c.nombre: conteo[c.id] for c in activas}
    if resumen != dict.fromkeys(NOMBRES, 5) or sum(conteo.values()) != 30:
        raise ValueError(f'El catálogo resultante no es el esperado: {resumen}')
    return nuevos, resumen


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--aplicar', action='store_true', help='Guarda los cambios en PostgreSQL.')
    args = parser.parse_args()
    if engine.dialect.name != 'postgresql':
        raise SystemExit('Cancelado: se requiere PostgreSQL, no SQLite.')
    with SessionLocal() as db:
        try:
            nombre = db.execute(text('SELECT current_database()')).scalar_one()
            usuario = db.execute(text('SELECT current_user')).scalar_one()
            if (nombre, usuario) != ('abastoconecta', 'abastoconecta_app'):
                raise ValueError('La base o el usuario no corresponden a la demo local.')
            nuevos, resumen = ampliar(db)
            print('Base:', nombre)
            print('Productos nuevos:', nuevos)
            for categoria in NOMBRES:
                print(f'{categoria}: {resumen[categoria]} productos')
            print('Total: 30 productos activos en 6 categorías.')
            if args.aplicar:
                db.commit()
                print('CAMBIOS GUARDADOS.')
            else:
                db.rollback()
                print('SIMULACIÓN: cambios revertidos; no se guardaron datos.')
        except Exception:
            db.rollback()
            raise
    engine.dispose()


if __name__ == '__main__':
    main()
