"""Prepara e importa fotografías aprobadas del catálogo, sin alterar inventario.
Desde backend: python gestionar_fotografias.py --preparar | --simular | --aplicar
"""
import argparse
import csv
import hashlib
from pathlib import Path
from sqlalchemy import select, text
from app.database import SessionLocal, engine
from app.models import Producto

BASE = Path(__file__).resolve().parent
MANIFIESTO = BASE.parent / 'docs' / 'creditos_fotografias.csv'
ORIGEN = BASE.parent / 'design' / 'fotografias'
DESTINO = BASE / 'app' / 'static' / 'productos'
CAMPOS = ['nombre', 'marca', 'presentacion', 'archivo', 'fuente', 'autor', 'licencia']


def preparar(productos):
    ORIGEN.mkdir(parents=True, exist_ok=True)
    MANIFIESTO.parent.mkdir(parents=True, exist_ok=True)
    if MANIFIESTO.exists():
        print('Manifiesto existente; se conserva:', MANIFIESTO)
        return
    with MANIFIESTO.open('x', encoding='utf-8-sig', newline='') as f:
        w = csv.DictWriter(f, fieldnames=CAMPOS)
        w.writeheader()
        for p in productos:
            w.writerow({'nombre': p.nombre, 'marca': p.marca, 'presentacion': p.presentacion})
    print('Manifiesto:', MANIFIESTO)
    print('Productos:', len(productos))
    print('Carpeta de fotografías aprobadas:', ORIGEN)


def imagen(archivo):
    if Path(archivo).name != archivo or '/' in archivo or '\\' in archivo:
        raise ValueError('Usa solo el nombre del archivo, sin rutas: ' + archivo)
    p = ORIGEN / archivo
    if not p.is_file() or p.is_symlink() or p.stat().st_size > 8 * 1024 * 1024:
        raise ValueError('Archivo ausente o superior a 8 MB: ' + archivo)
    datos = p.read_bytes()
    ext = p.suffix.lower()
    if ext in ('.jpg', '.jpeg') and datos.startswith(b'\xff\xd8\xff'):
        ext = '.jpg'
    elif ext == '.png' and datos.startswith(b'\x89PNG\r\n\x1a\n'):
        pass
    elif ext == '.webp' and datos[:4] == b'RIFF' and datos[8:12] == b'WEBP':
        pass
    else:
        raise ValueError('Formato o firma de imagen no admitido: ' + archivo)
    return datos, hashlib.sha256(datos).hexdigest() + ext


def importar(db, productos, aplicar):
    por_clave = {(p.nombre, p.marca, p.presentacion): p for p in productos}
    if len(por_clave) != len(productos):
        raise ValueError('Hay productos con identidad duplicada.')
    pendientes = []
    vistas = set()
    with MANIFIESTO.open(encoding='utf-8-sig', newline='') as f:
        lector = csv.DictReader(f)
        if lector.fieldnames != CAMPOS:
            raise ValueError('Conserva las columnas originales del CSV.')
        for fila in lector:
            clave = tuple(fila[c] for c in CAMPOS[:3])
            if clave not in por_clave or clave in vistas:
                raise ValueError('Producto inexistente o repetido: ' + repr(clave))
            vistas.add(clave)
            archivo = fila['archivo'].strip()
            if not archivo:
                continue
            if not all(fila[c].strip() for c in ('fuente', 'autor', 'licencia')):
                raise ValueError('Faltan créditos para ' + archivo)
            datos, nombre = imagen(archivo)
            pendientes.append((por_clave[clave], datos, nombre))
    if aplicar:
        DESTINO.mkdir(parents=True, exist_ok=True)
    for p, datos, nombre in pendientes:
        url = '/media/productos/' + nombre
        if aplicar:
            destino = DESTINO / nombre
            if destino.exists() and destino.read_bytes() != datos:
                raise ValueError('Conflicto de archivo: ' + nombre)
            if not destino.exists():
                destino.write_bytes(datos)
            p.imagen_url = url
        print(p.nombre, '->', url)
    print('Fotografías aprobadas en el manifiesto:', len(pendientes))
    print('Filas sin fotografía:', len(productos) - len(pendientes))
    if aplicar:
        db.commit()
        print('Referencias guardadas. Los precios y existencias no se modificaron.')
    else:
        print('SIMULACIÓN: no se escribieron imágenes ni cambios en la base.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    grupo = parser.add_mutually_exclusive_group(required=True)
    for modo in ('preparar', 'simular', 'aplicar'):
        grupo.add_argument('--' + modo, action='store_true')
    args = parser.parse_args()
    if engine.dialect.name != 'postgresql':
        raise SystemExit('Se requiere PostgreSQL.')
    with SessionLocal() as db:
        if tuple(db.execute(text('SELECT current_database(), current_user')).one()) != ('abastoconecta', 'abastoconecta_app'):
            raise SystemExit('Base o usuario no esperado.')
        if args.aplicar:
            db.execute(text('SELECT pg_advisory_xact_lock(78110426)'))
        productos = list(db.scalars(select(Producto).where(Producto.activo.is_(True)).order_by(Producto.id)))
        if args.preparar:
            preparar(productos)
        else:
            importar(db, productos, args.aplicar)

if __name__ == '__main__':
    main()
