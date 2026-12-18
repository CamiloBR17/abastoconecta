# Backend y arranque reproducible

Esta guía corresponde al prototipo funcional integrado el 18 de diciembre de 2026. El backend se ejecuta en Windows PowerShell, con Python 3.12.10 y PostgreSQL. Las pruebas automatizadas usan SQLite aislada.

## 1. Requisitos

- Git y acceso al repositorio.
- Python 3.12 (versión probada: 3.12.10).
- PostgreSQL en ejecución local (versión usada en laboratorio: 19.0).
- Android Studio, SDK 37 para compilar, emulador y JDK de JetBrains 25, según la configuración de Gradle del repositorio. Gradle Wrapper 9.6.0; Android Gradle Plugin 9.5.3. El emulador probado usa API 36.1; minSdk de la aplicación: 26.
- Conexión a Internet para descargar dependencias en la primera instalación.

Los comandos siguientes son para una **instalación nueva de demostración**. Si la base, el rol y el entorno virtual ya existen, no repetir su creación ni sobrescribir las credenciales.

## 2. Clonar e instalar dependencias

```powershell
git clone https://github.com/CamiloBR17/abastoconecta.git
Set-Location .\abastoconecta\backend
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements-lock-windows.txt
```

El fichero de bloqueo conserva las versiones del laboratorio. requirements.txt declara intervalos de compatibilidad. No actualizar dependencias de una instalación que ya funciona antes de la demostración.

## 3. Preparar PostgreSQL (solo en una instalación nueva)

Conectar al servidor con el rol administrador mediante psql. Si psql no está en PATH, utilizar la ruta completa de su instalación.

```powershell
psql -h 127.0.0.1 -p 5432 -U postgres -d postgres -W
```

En el intérprete psql, crear una cuenta limitada y una base de prueba:

```sql
CREATE ROLE abastoconecta_app WITH LOGIN NOSUPERUSER NOCREATEDB
    NOCREATEROLE NOREPLICATION NOBYPASSRLS;
\password abastoconecta_app
CREATE DATABASE abastoconecta OWNER abastoconecta_app ENCODING 'UTF8';
\q
```

La orden de psql pide introducir la contraseña sin mostrarla. No usar la cuenta postgres en el servidor de aplicación.

## 4. Configurar variables de entorno

Desde backend, en la misma terminal que se usará para inicializar y arrancar:

```powershell
$segura = Read-Host "Contrasena PostgreSQL de abastoconecta_app" -AsSecureString
$clara = [System.Net.NetworkCredential]::new("", $segura).Password
$codificada = [System.Uri]::EscapeDataString($clara)
$env:DATABASE_URL = "postgresql+psycopg://abastoconecta_app:$codificada@127.0.0.1:5432/abastoconecta"
Remove-Variable segura, clara, codificada

$env:ABASTOCONECTA_SECRET_KEY = (
    .\.venv\Scripts\python.exe -c "import secrets; print(secrets.token_hex(32))"
)
```

No mostrar la URL de conexión completa, la contraseña ni el secreto. La configuración se mantiene en el proceso actual. Al cerrar la terminal debe restablecerse. Cambiar el secreto JWT invalida los tokens emitidos con el anterior; volver a iniciar sesión en Android.

El código usa os.getenv; el simple hecho de crear backend/.env no exporta las variables para los scripts Python. Si se utiliza un .env privado para Uvicorn, cargarlo explícitamente con --env-file .env. El ejemplo .env.example no contiene un secreto real. Nunca publicar .env.

Verificar conexión sin revelar valores sensibles:

```powershell
@'
from sqlalchemy import text
from app.database import engine
assert engine.dialect.name == "postgresql"
with engine.connect() as conn:
    print(conn.execute(text("SELECT current_database(), current_user")).one())
engine.dispose()
'@ | .\.venv\Scripts\python.exe -
```

Resultado esperado: ('abastoconecta', 'abastoconecta_app').

## 5. Inicializar catálogo y referencias multimedia

En una base de datos nueva, ejecutar exactamente en este orden:

```powershell
.\.venv\Scripts\python.exe -m app.seed
.\.venv\Scripts\python.exe .\ampliar_catalogo.py
.\.venv\Scripts\python.exe .\ampliar_catalogo.py --aplicar
.\.venv\Scripts\python.exe .\gestionar_fotografias.py --simular
.\.venv\Scripts\python.exe .\gestionar_fotografias.py --aplicar
```

El primer comando crea tablas y dos usuarios de demostración, cuatro categorías y cuatro productos base. La ampliación requiere PostgreSQL, la base abastoconecta y el usuario abastoconecta_app. La simulación comprueba la estructura y revierte los cambios de datos. La aplicación registra seis categorías con cinco productos cada una. Los importadores preservan el inventario existente y no reinician los pedidos. Para la demo completa, no omitir la importación de imágenes, aunque los PNG ya estén en Git.

El importador verifica el manifiesto, formato y tamaño de las imágenes, y registra rutas relativas con nombres SHA-256. Las cuatro ilustraciones se incluyen con sus créditos; 26 entradas siguen sin imagen. Si los datos iniciales no coinciden con lo esperado, detenerse; no borrar una base existente para corregirlo.

## 6. Iniciar FastAPI

```powershell
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

Mantener la terminal abierta. Ctrl+C detiene el proceso.

En otra terminal:

```powershell
Invoke-RestMethod "http://127.0.0.1:8000/health"
$productos = Invoke-RestMethod "http://127.0.0.1:8000/api/v1/productos?limite=100&offset=0"
$categorias = Invoke-RestMethod "http://127.0.0.1:8000/api/v1/categorias"
$productos.Count
$categorias.Count
($productos | Where-Object { $_.imagen_url }).Count
```

Resultado esperado de la demo completa: 30 productos, seis categorías y cuatro referencias multimedia. /health verifica que el servidor responde; no ejecuta una consulta a la base.

Swagger UI: http://127.0.0.1:8000/docs. Panel de pruebas: http://127.0.0.1:8000/pruebas.

## 7. Ejecutar Android

1. En Android Studio, abrir la carpeta android del repositorio.
2. Configurar un SDK con plataforma 37 y Gradle JDK compatible con el criterio JetBrains 25. El JDK de Android Studio usado en el laboratorio era el jbr incluido.
3. Sincronizar Gradle. El Wrapper fija Gradle 9.6.0.
4. Abrir Device Manager y crear o iniciar un emulador (API 26 o posterior; probado con 36.1).
5. Elegir configuración app y variante debug. Ejecutar con Run.
6. Iniciar sesión como ana@ejemplo.test, contraseña Demo12345!.
7. Comprobar catálogo, carrito y pedidos.

El cliente apunta a http://10.0.2.2:8000/. Es una dirección especial del emulador para acceder al host Windows. No usar 127.0.0.1 dentro del emulador para acceder a Uvicorn. La excepción de HTTP sin cifrar está restringida a 10.0.2.2 en debug. La configuración principal prohíbe HTTP sin cifrar; para release se requiere configurar un servidor HTTPS real. No se necesita exponer el puerto al exterior.

Opcional: desde android, si JAVA_HOME ya apunta al JDK completo de JetBrains 25:

```powershell
.\gradlew.bat :app:assembleDebug
```

## 8. Pruebas

En una terminal **separada**, desde backend, utilizar SQLite de memoria para el motor de arranque de la aplicación y las bases temporales de las fixtures de pytest:

```powershell
$env:DATABASE_URL = "sqlite:///:memory:"
$env:ABASTOCONECTA_SECRET_KEY = (
    .\.venv\Scripts\python.exe -c "import secrets; print(secrets.token_hex(32))"
)
.\.venv\Scripts\python.exe -m pytest -v
```

Resultado registrado: 8 passed, 1 warning. No usar las variables de esta terminal para levantar el servidor PostgreSQL posteriormente.

En otra terminal, con Uvicorn activo y datos ficticios:

```powershell
$env:ABASTO_URL = "http://127.0.0.1:8000"
.\.venv\Scripts\python.exe probar_http.py
```

El script comprueba 13 solicitudes HTTP, utiliza una clave única y deja un pedido cancelado; restituye inventario al finalizar exitosamente. Requiere al menos dos unidades del producto base 1 y su precio de demostración de 189.90. Si hay un fallo intermedio, revisar el estado del pedido e inventario antes de repetir. No ejecutar contra datos de producción. El registro se genera localmente en evidencias/http.json.

## 9. Seguridad y límites

Las cuentas de seed son ficticias y se usan solo localmente. El servidor verifica un JWT HS256 con vigencia de dos horas y el propietario de cada pedido. No hay renovación, revocación de JWT, registro de nuevos usuarios ni autenticación multifactor. No existe un despliegue público. El piloto no requiere proveedores externos durante el uso; la pérdida de conexión se gestiona en Android.

Para detalles sobre arquitectura, operaciones, códigos HTTP, transacciones, modelo relacional y aspectos pendientes, véase [informe técnico](../docs/INFORME_TECNICO.md).
