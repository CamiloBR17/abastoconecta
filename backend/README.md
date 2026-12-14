# AbastoConecta — prototipo inicial del backend

Este proyecto es un **primer avance ejecutable del servidor** que acompañará las etapas 2 y 3 del Proyecto integrador. Incluye la API de catálogo y pedidos, persistencia, control de acceso, cálculos del lado del servidor, cancelación lógica y pruebas. **Todavía no incluye la aplicación Android**, que debe desarrollarse e integrarse antes de la presentación.

## 1. Abrir en VS Code (Windows PowerShell)

Descomprime el ZIP, abre la carpeta `AbastoConecta_Backend` en Visual Studio Code y abre **Terminal > Nuevo terminal**.

```powershell
py -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
```

Si no permite activar, puedes ejecutar `Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass` en esa terminal y volver a activar. Instala Python 3.11 o posterior si tu equipo no lo tiene.

## 2. Usar base de datos local SQLite para la primera ejecución

Para comenzar no hace falta PostgreSQL: el backend utiliza `abastoconecta.db` **solo como base de datos de demostración local**. El diseño final de la etapa 2 sigue proponiendo PostgreSQL y puede conectarse cuando esté instalado con `DATABASE_URL=postgresql+psycopg://...`.

Inicializar datos ficticios:

```powershell
python -m app.seed
```

Se crean dos cuentas ficticias:
- `ana@ejemplo.test` / `Demo12345!`
- `luis@ejemplo.test` / `Demo12345!`

**No uses esas cuentas o la clave de desarrollo en un servidor público.** Para pruebas locales sirve; antes de publicar cambia credenciales y establece una variable de entorno `ABASTOCONECTA_SECRET_KEY` larga y aleatoria.

## 3. Iniciar servidor

```powershell
python -m uvicorn app.main:app --reload
```

Abre:
- `http://127.0.0.1:8000/docs` — pruebas interactivas.
- `http://127.0.0.1:8000/health` — prueba del estado.
- `http://127.0.0.1:8000/openapi.json` — contrato OpenAPI.

## 4. Prueba manual esencial en `/docs`

1. Ejecuta `POST /api/v1/auth/login` con `{"correo":"ana@ejemplo.test","contrasena":"Demo12345!"}`.
2. Copia `access_token` y usa el botón **Authorize** de Swagger para establecer el token de tipo Bearer.
3. Consulta `GET /api/v1/categorias` y `GET /api/v1/productos`.
4. Ejecuta `POST /api/v1/pedidos`. Introduce en el encabezado `Idempotency-Key` el texto `pedido-demo-0001` y en el cuerpo `{"articulos":[{"producto_id":1,"cantidad":2}]}`.
5. Debe mostrar HTTP 201, total calculado por el servidor y estado `CONFIRMADO`.
6. Vuelve a consultar el producto 1 para ver que disminuyó su stock.
7. Ejecuta `GET /api/v1/pedidos/{id}` con el identificador devuelto.
8. Ejecuta `PATCH /api/v1/pedidos/{id}` con una cantidad menor para verificar el ajuste.
9. Ejecuta `DELETE /api/v1/pedidos/{id}` para cancelar lógicamente y restituir existencias.
10. Prueba un pedido con cantidad cero: obtendrás 422; prueba exceder existencias: 409.

> En Swagger UI, el token se proporciona mediante **Authorize** (seguridad HTTP Bearer). Esta es una demostración local con datos ficticios.

## 5. Pruebas automatizadas

Con el servidor apagado o encendido, desde la misma carpeta:

```powershell
python -m pytest -q
```

Las pruebas crean una base de datos temporal y verifican consultas, autenticación, transacciones, idempotencia, modificación, cancelación, validación y autorización. No modifican los datos del ejemplo `abastoconecta.db`.

## 6. ¿Cómo se conectará Android?

En Android Studio se creará un proyecto Kotlin / Jetpack Compose con pantallas de inicio de sesión, catálogo, detalle, carrito y pedidos. La capa de repositorio consumirá `http://10.0.2.2:8000` **solo cuando se use el emulador Android con FastAPI ejecutándose en la misma computadora**. En un teléfono físico se usará la IP local de la computadora y se configurará el firewall/red; para cualquier despliegue fuera del laboratorio debe configurarse HTTPS y no dejar tráfico HTTP sin cifrar.

## 7. Limitaciones conocidas y trabajo pendiente

- La app Android **no está incluida** en este avance.
- La versión inicial crea tablas con `create_all`; faltan migraciones, administración de usuarios, política de recuperación de contraseña y auditoría completa.
- No se ha validado aún el comportamiento sobre PostgreSQL ni se han ejecutado pruebas reales de carga o concurrencia en servidor remoto.
- Los endpoints son un prototipo académico, no un sistema listo para producción; el servidor HTTP local no debe exponerse a Internet.
- La lógica de creación usa transacciones y actualización condicional de inventario. Debe complementarse con pruebas concurrentes reales en PostgreSQL.

## Relación con los seis requerimientos

| Requisito | Situación |
|---|---|
| RF-01 Catálogo por categoría | Backend implementado |
| RF-02 Detalle de producto | Backend implementado |
| RF-03 Carrito Android | Pendiente de cliente móvil |
| RF-04 Confirmar pedido | Backend implementado |
| RF-05 Modificar/cancelar | Backend implementado |
| RF-06 Control de acceso a pedidos | Backend implementado, requiere pruebas de seguridad adicionales |

Este archivo es material de estudio y base de implementación. La **entrega documental de la Actividad 7** se encuentra por separado en `A7_JCBR.pdf`.

## Actualización etapa 3 — versión 0.2.0 (13 de diciembre de 2026)

Esta versión conserva el backend anterior, incorpora el listado de pedidos del cliente, una consulta con bloqueo de fila para las modificaciones en PostgreSQL (aún no probada en ese motor), dos pruebas adicionales y un cliente de pruebas independiente. Las ocho pruebas automatizadas pasaron con Python 3.13.5 y SQLite. El archivo `evidencias/http.json` registra 13 solicitudes HTTP efectivamente ejecutadas contra Uvicorn, en una red local virtual de un único equipo. No son pruebas entre dos dispositivos físicos ni capturas de Postman. Los datos son ficticios. El campo imagen_url sigue vacío y la app Android está pendiente.

### Arranque reproducible en PowerShell, sin activar el entorno

```powershell
py -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m app.seed
.\.venv\Scripts\python.exe -m pytest -q
.\.venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

En una segunda terminal de la misma carpeta:

```powershell
.\.venv\Scripts\python.exe probar_http.py
```

El script usa una clave nueva por ejecución, obtiene el ID del pedido de la respuesta y verifica el resultado. Ejecutar únicamente con datos ficticios de prueba. No se incluye una base de datos preexistente en el ZIP. El panel auxiliar `/pruebas` permite enviar solicitudes desde el navegador sin depender de una CDN; está incluido como ayuda y no se verificó su interfaz gráfica en el entorno de laboratorio. Los registros previos se conservan en `evidencias/`; `probar_http.py` actualiza `http.json` al reproducir las pruebas. Para guardar la salida nueva:

```powershell
.\.venv\Scripts\python.exe probar_http.py | Tee-Object -FilePath evidencias\http_local.txt
```

### Prueba por LAN

Usa solo tu red privada y datos ficticios. Detén Uvicorn y reinícialo con `--host 0.0.0.0`. Consulta `ipconfig`, identifica la IPv4 de la interfaz Wi-Fi (no la del adaptador virtual) y abre en el segundo equipo `http://IP_DE_TU_LAPTOP:8000/health` y `/pruebas`. Si Windows solicita permiso, habilita solo la red privada si es de confianza; no desactives el firewall. No abras el puerto al Internet. En una instalación real se requiere HTTPS, secreto JWT fuerte, restricciones de acceso, migraciones y pruebas de concurrencia.

### Preparación para la defensa

- `main.py`: explica el decorador `@app.post`, el modelo de entrada `PedidoDatos`, la función `crear_pedido` y la respuesta 201.
- `models.py`: explica claves primarias, foráneas, relación entre Pedido y DetallePedido, y tipo Numeric.
- `database.py`: diferencia entre motor, sesión y transacción.
- `security.py`: diferencia entre hash de contraseña, token firmado y autorización por propietario.
- `change_stock`: explica actualización condicional y rollback; el bloqueo de fila PostgreSQL es una mejora implementada pero todavía sin prueba de integración.
- `DELETE`: cancelación lógica, no borrado físico; permite conservar historial y restituir existencias.
- `probar_http.py`: diferencia entre pruebas de integración vía HTTP y pruebas TestClient.

Antes de la defensa del 18 de diciembre falta verificar este código en tu laptop, configurar PostgreSQL, desarrollar el cliente Android, añadir imágenes y completar la prueba de red desde otro dispositivo. El reporte distingue estos pendientes de los resultados comprobados.
