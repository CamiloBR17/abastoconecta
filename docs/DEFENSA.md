# Defensa técnica de AbastoConecta

**Juan Camilo Bedoya Restrepo — UVM — 18 de diciembre de 2026**

## Guion de demostración (5–7 minutos)

1. **Problema (30 s):** “Desarrollé un prototipo de preventa B2B que permite consultar el catálogo, confirmar pedidos y centralizar el control de existencias mediante un servicio REST. El cliente Android no accede directamente a PostgreSQL.”
2. **Arquitectura (45 s):** “Kotlin y Compose son la presentación; ViewModel y Repository gestionan estado y comunicación. Retrofit envía HTTP/JSON. FastAPI dirige solicitudes a servicios, valida entradas y usa SQLAlchemy con PostgreSQL. Los archivos estáticos se sirven por una ruta independiente.”
3. **Servicio (45 s):** mostrar http://127.0.0.1:8000/docs. Mostrar GET productos, POST pedidos, GET/PATCH/DELETE pedidos. Aclarar que /health solo comprueba que responde la API.
4. **Aplicación (2 min):** iniciar sesión con Ana; buscar un producto; observar stock; añadir dos unidades de cola, si están disponibles; confirmar; abrir historial; modificar a una unidad y cancelar. Verificar existencias restituidas. No repetir un pedido si quedó pendiente por fallo de red sin consultar historial.
5. **Código (1 min):** mostrar routers/pedidos.py, services/pedidos.py (change_stock, crear_pedido, modificar_pedido y cancelar_pedido), security.py, models.py y AbastoApi.kt. Explicar cómo un mismo JSON se convierte en esquema y DTO.
6. **Cierre (45 s):** mostrar pytest, resultados HTTP y ramas Git. “La demo funciona con datos ficticios. Tiene ocho pruebas automatizadas aprobadas y trece solicitudes HTTP verificadas; todavía no tengo una prueba de estrés en PostgreSQL. Para producción utilizaría HTTPS, migraciones, gestión de secretos y pruebas de concurrencia.”

## Cinco preguntas técnicas probables

### 1. ¿Por qué REST y cómo intercambian datos Android y Python?

REST usa recursos identificados por URL y métodos HTTP. Android usa Retrofit, con métodos suspend y DTO Kotlin anotados con SerializedName para compatibilidad de nombres JSON. FastAPI recibe el cuerpo, Pydantic valida el esquema, los servicios procesan la acción y el router devuelve una representación JSON. El catálogo se consulta con GET; POST registra, PATCH actualiza y DELETE cancela. /api/v1 delimita la versión de las rutas.

**Archivos:** AbastoApi.kt, ApiClient.kt, routers/pedidos.py, schemas.py.

### 2. ¿Cómo aseguras que no se vendan existencias que no tienes?

change_stock ejecuta un UPDATE con condición Producto.stock >= delta. No basta consultar el stock antes de descontar; la condición se evalúa en la operación de base de datos. Si rowcount no es 1, se devuelve 409. Si falla otro artículo, rollback revierte la transacción. Las ediciones del mismo pedido usan SELECT FOR UPDATE en PostgreSQL. Las restricciones CHECK también impiden stock negativo.

**Archivos:** services/pedidos.py, models.py. **Límite:** diseñé mecanismos de concurrencia, pero no he ejecutado una prueba de carga concurrente en PostgreSQL.

### 3. ¿Qué ocurre si el usuario presiona confirmar dos veces o pierde Internet?

El móvil genera un UUID que envía en Idempotency-Key, manteniéndolo ante errores ambiguos mientras conserva el estado en memoria. El servidor combina cliente y clave con una restricción única y verifica una huella SHA-256 de la lista de productos y cantidades normalizada. Si ya existe con el mismo contenido devuelve el pedido, sin descontar stock otra vez; si el contenido cambia devuelve 409. POST retorna 201 incluso en una repetición válida según el contrato implementado.

**Archivos:** AbastoViewModel.kt, services/pedidos.py, models.py. **Límite:** no persiste la clave al cerrar la aplicación.

### 4. ¿Cómo distingues autenticación y autorización?

Autenticación es comprobar identidad; verifico contraseña mediante PBKDF2 con sal y emito JWT HS256 vigente dos horas. Autorización es decidir si puede acceder a un recurso; current_user verifica el token y one_of_my_orders consulta con ID del pedido y del propietario. Un usuario no puede recuperar el pedido de otro solo cambiando el ID. JWT se firma, no implica cifrar su contenido.

**Archivos:** security.py, services/acceso.py, services/pedidos.py. **Límite:** no hay roles administrativos, revocación ni refresh tokens en esta versión.

### 5. ¿Por qué cancelación lógica y transacciones?

DELETE cambia CONFIRMADO a CANCELADO y conserva los datos para trazabilidad. Las cantidades se devuelven al inventario dentro de la misma transacción. Una segunda cancelación recibe 409 porque el pedido ya no está confirmado. El método PATCH reemplaza la lista de líneas y recalcula el total con los precios consultados en servidor. Numeric y Decimal evitan cálculos monetarios con float.

**Archivos:** services/pedidos.py, models.py.

## Preguntas adicionales

| Pregunta | Respuesta que debo poder explicar |
| --- | --- |
| ¿Qué representa 422? | El esquema o parámetro no pasa validación; cantidad 0, lista vacía o producto repetido. |
| ¿Qué diferencia hay entre 401, 404 y 409? | 401 identidad no válida; 404 recurso ausente o ajeno; 409 conflicto de estado, stock o clave reutilizada. |
| ¿Qué hace Depends(get_db)? | Inyecta una sesión de base de datos por solicitud y libera sus recursos al finalizar. |
| ¿Para qué sirven los DTO? | Representan datos del contrato REST en Kotlin y permiten deserializar JSON. |
| ¿Por qué no integrar directamente Android con PostgreSQL? | Centralizo reglas, seguridad y contrato, sin distribuir credenciales de BD al cliente. |
| ¿Qué hace StateFlow? | Expone el estado observable de la interfaz; Compose vuelve a representar lo que cambia. |
| ¿Cómo se cargan las imágenes? | API devuelve imagen_url relativa, Android forma la URL del servidor y Coil descarga el archivo; el UUID no tiene relación con imágenes. |
| ¿Por qué existen dos bases de datos? | PostgreSQL es la demo completa; SQLite temporal permite ejecutar pruebas aisladas y rápidas, no equivalente a probar bloqueos reales en PostgreSQL. |
| ¿Qué pruebas hiciste? | Ocho casos automatizados con TestClient y SQLite; trece solicitudes HTTP reales contra PostgreSQL; flujo e imágenes del emulador comprobados manualmente. |
| ¿Qué cambiarías para producción? | HTTPS, migraciones, secretos gestionados, rate limiting, protección contra abuso, pruebas concurrentes, observabilidad y configuración de release. |

## Checklist antes de exponer

- PostgreSQL iniciado; API /health responde 200 y catálogo devuelve 30 registros.
- Android en debug iniciado; sesión válida con datos de prueba.
- Reservar al menos dos unidades del producto 1 para el ejemplo; comprobar stock antes de confirmar.
- Abrir Swagger UI, repositorio GitHub y carpeta de código en el editor.
- No mostrar el secreto JWT, URL de conexión con contraseña, archivo .env real ni credenciales personales.
- Guardar el enlace del repositorio y confirmar que el profesor tiene permiso para acceder.
- Explicar que el proyecto es individual, de laboratorio y con datos ficticios.
- Si el profesor pide resultados, distinguir entre pruebas ya realizadas y mejoras previstas.
