# AbastoConecta: servicio web REST de preventa B2B

**Universidad del Valle de México — Campus Guadalajara Sur**

**Asignatura:** Tecnologías de construcción de servicios web  
**Proyecto integrador — presentación final**  
**Estudiante:** Juan Camilo Bedoya Restrepo  
**Modalidad:** individual  
**Lugar y fecha:** Guadalajara, Jalisco, 18 de diciembre de 2026

## 1. Portada, ficha y arranque rápido

Desarrollé AbastoConecta como un prototipo académico de integración entre una aplicación Android y un servidor de gestión de productos y pedidos. Su finalidad consiste en centralizar el intercambio de información para que un comercio pueda consultar existencias y enviar sus pedidos a una distribuidora, con validaciones en el servidor y persistencia relacional.

| Elemento | Descripción |
| --- | --- |
| Nombre | AbastoConecta |
| Estilo | REST sobre HTTP, mensajes JSON y archivos estáticos para imágenes |
| Contrato | API versión 0.2.0, rutas de negocio /api/v1 |
| Repositorio | https://github.com/CamiloBR17/abastoconecta |
| Código funcional integrado | commit 92df2edbab2be1a463e62d94ee52b236e5c86827 |
| URL de laboratorio | http://127.0.0.1:8000 |
| Cliente Android | http://10.0.2.2:8000/ dentro del emulador |
| Documentación | /docs y /openapi.json |
| Entorno probado | Windows, Python 3.12.10, PostgreSQL 19.0 y emulador Android 36.1 |
| Arranque | Entorno virtual Python, PostgreSQL local y Gradle Wrapper |
| Estado | Prototipo académico funcional; no servicio público de producción |

La instalación nueva se reproduce mediante los comandos de [arranque del backend](../backend/README.md): clonar, preparar PostgreSQL y sus variables de entorno, instalar dependencias, sembrar datos de demostración, ampliar el catálogo, importar imágenes e iniciar Uvicorn. Después se ejecuta la variante debug del módulo app en Android Studio.

El repositorio requiere acceso autorizado si permanece privado. Las URL locales no son accesibles desde Internet; para evaluar el proyecto, el profesor debe clonar, configurar y ejecutar el servicio en su propio entorno o visualizar la demostración en el equipo del estudiante.

## 2. Alcance funcional y metodología

### Problema y solución

El proyecto plantea un escenario de demostración para una distribuidora que necesita centralizar la consulta de productos, la reserva de inventario y la recepción de pedidos de pequeños comercios. Un servicio REST desacopla el cliente móvil de la persistencia y mantiene las reglas críticas centralizadas. Los beneficios —menor recaptura de datos, trazabilidad y mejor control de stock— son esperados, no mediciones reales de una empresa.

| Capacidad | Implementación |
| --- | --- |
| RF-01 Catálogo | 30 productos activos, seis categorías, paginación y filtro; búsqueda global local en Android |
| RF-02 Detalle | Consulta GET por identificador, con presentación, precio, existencias y URL multimedia |
| RF-03 Carrito | Mapa producto-cantidad en memoria; validación preliminar en la interfaz |
| RF-04 Confirmación | POST autenticado; cálculo del total en servidor, ajuste de inventario y clave de idempotencia |
| RF-05 Modificación y cancelación | PATCH con nueva lista de artículos; DELETE cambia estado y devuelve existencias |
| RF-06 Control de acceso | JWT verificado y restricción por propietario; historial individual |

No incluí pagos, facturación, gestión logística, alta administrativa de productos, registro de clientes, recuperación de cuenta, sincronización offline, caché distribuida ni despliegue público. Las existencias y precios son ficticios, al igual que los usuarios de prueba. Las cuatro imágenes de Marca Demo son ilustraciones generadas mediante IA; los otros 26 productos cuentan con recursos gráficos ilustrativos locales; no se presentan como fotografías reales.

### Metodología individual

Organicé el trabajo incrementalmente: primero definí los recursos y el contrato REST; posteriormente desarrollé la persistencia, autenticación y operaciones CRUD; después separé el backend por responsabilidades, incorporé Android y amplié la experiencia comercial. Cada incremento se probó y se conservó mediante Git, sin asumir reuniones ni coordinación de un equipo inexistente.

| Rama | Trabajo integrado |
| --- | --- |
| feature/configuracion | Configuración desde entorno y secreto JWT obligatorio |
| feature/arquitectura-modular | Separación de rutas, esquemas y servicios |
| feature/android-base | Cliente nativo y comunicación REST |
| feature/android-comercial | Autenticación, catálogo, carrito y pedidos |
| feature/experiencia-comercial | Ampliación del catálogo, búsqueda e imágenes |
| main | Integración mediante merges explícitos |

El commit 5f0ad87 incorporó las ilustraciones y sus créditos; el merge 92df2ed integró el cliente móvil y el catálogo multimedia. La igualdad de árboles entre main y la rama funcional se verificó antes de publicar main. El contrato OpenAPI conservado en docs/openapi.json complementa la documentación dinámica.

## 3. Arquitectura y flujo de peticiones

### Componentes y separación de responsabilidades

```mermaid
flowchart TB
    subgraph C["Nivel de presentación — Android"]
        UI["Compose / Material 3"]
        VM["AbastoViewModel + StateFlow"]
        Repo["AbastoRepository"]
        HTTP["Retrofit + OkHttp"]
        UI --> VM --> Repo --> HTTP
    end
    subgraph S["Nivel de aplicación — FastAPI / Uvicorn"]
        R["APIRouter: acceso, catálogo, pedidos"]
        V["Pydantic / dependencias JWT"]
        L["Servicios de dominio"]
        D["Sesión SQLAlchemy / Psycopg"]
        R --> V --> L --> D
        M["StaticFiles: /media/productos"]
    end
    subgraph P["Persistencia"]
        DB[("PostgreSQL: tablas relacionales")]
        F[("Archivos PNG locales")]
    end
    HTTP -->|"HTTP / JSON"| R
    D --> DB
    UI -->|"Coil: GET imagen"| M
    M --> F
```

En Android, MainActivity.kt configura el tema y el ViewModel. AbastoApp.kt presenta las pantallas y observa StateFlow. AbastoViewModel.kt gestiona estado de carga, sesión, carrito, pedidos y errores. AbastoRepository.kt organiza llamadas y cabeceras; AbastoApi.kt define DTO y operaciones Retrofit; ApiClient.kt configura la URL y los tiempos máximos de conexión, lectura y escritura.

En Python, main.py reúne los routers; schemas.py valida entradas; security.py autentica; routers/ traduce HTTP hacia services/; models.py define las entidades; database.py configura un motor y sesiones SQLAlchemy. No se introduce una capa ficticia de repositorios en el backend: los servicios acceden mediante la sesión ORM.

### Secuencia de confirmación

```mermaid
sequenceDiagram
    actor C as Comercio
    participant V as ViewModel
    participant R as Retrofit / Repository
    participant A as Router REST
    participant S as Servicio de pedidos
    participant P as PostgreSQL
    C->>V: Confirmar carrito
    V->>V: Generar o conservar UUID
    V->>R: Artículos y clave
    R->>A: POST /api/v1/pedidos + Bearer + Idempotency-Key
    A->>A: Validación Pydantic y autenticación
    A->>S: Crear pedido
    S->>P: Bloquear cliente / consultar clave
    alt Clave y contenido ya registrados
      P-->>S: Pedido existente
    else Nueva confirmación
      S->>P: Descontar stock de forma condicional
      S->>P: Insertar pedido y detalles / commit
    end
    S-->>A: Representación del pedido
    A-->>R: HTTP 201 + JSON
    R-->>V: PedidoDto
    V->>R: Actualizar catálogo
    V-->>C: Confirmación y existencias actualizadas
```

Si la clave ya existe con un contenido distinto, la API devuelve 409. Si algún artículo no tiene existencias suficientes, la creación se revierte mediante rollback.

### Concurrencia, asincronía y almacenamiento

Las rutas de negocio son funciones síncronas def ejecutadas por FastAPI; no se usa AsyncSession ni se declara que todas las consultas SQL sean asíncronas. Android emplea funciones suspend, viewModelScope.launch y StateFlow; la interfaz evita iniciar otra operación controlada mientras busy es verdadero.

El servicio de creación usa SELECT FOR UPDATE sobre el cliente, una unicidad compuesta cliente-clave y una huella SHA-256 del contenido normalizado. La modificación y cancelación bloquean la fila del pedido en PostgreSQL. La actualización de existencias usa una condición SQL stock >= delta y revisa rowcount; las operaciones ordenan productos por ID para reducir conflictos de orden de bloqueo. El commit confirma el conjunto; los errores provocan rollback. Esta estrategia protege operaciones concurrentes, pero todavía no se ejecutó una prueba de carga ni una contienda simultánea reproducible sobre PostgreSQL.

PostgreSQL mantiene los datos; los importadores usan un bloqueo asesor transaccional para serializar su ejecución. Las imágenes se almacenan como archivos locales y se referencian mediante URL relativa; su nombre deriva de SHA-256. Coil las carga al solicitarlas. El carrito y el token viven en memoria del cliente; el catálogo se vuelve a consultar. No hay Redis, caché distribuida ni política propia de invalidación de caché; no se usa caché para decidir las existencias.

No existen dependencias de servicios externos durante la demo; la descarga inicial de dependencias y herramientas sí necesita Internet. Las imágenes están incluidas en el repositorio.

## 4. Contrato REST y modelo de datos

### Operaciones

Base: http://127.0.0.1:8000. Los pedidos requieren Authorization: Bearer [token]. El catálogo y el estado son públicos en el entorno local.

| Método y ruta | Entrada | Salida exitosa | Errores relevantes |
| --- | --- | --- | --- |
| GET /health | Sin parámetros | 200, estado y nombre | — |
| POST /api/v1/auth/login | correo, contrasena | 200, access_token, token_type, cliente_id | 401, 422 |
| GET /api/v1/categorias | Sin parámetros | 200, arreglo de categorías | — |
| GET /api/v1/productos | categoria_id opcional, limite 1–100 (50 por defecto), offset >= 0 | 200, arreglo de productos | 422 |
| GET /api/v1/productos/{ident} | ID | 200, producto | 404, 422 |
| POST /api/v1/pedidos | artículos; cabecera Idempotency-Key de 8–100 caracteres | 201, pedido | 400, 401, 404, 409, 422 |
| GET /api/v1/pedidos | Bearer | 200, pedidos del propietario | 401 |
| GET /api/v1/pedidos/{ident} | Bearer, ID | 200, pedido | 401, 404, 422 |
| PATCH /api/v1/pedidos/{ident} | Bearer, ID, lista completa de artículos | 200, pedido modificado | 401, 404, 409, 422 |
| DELETE /api/v1/pedidos/{ident} | Bearer, ID | 200, pedido CANCELADO | 401, 404, 409, 422 |
| GET /media/productos/{archivo} | Nombre del archivo | 200, imagen PNG u otro formato admitido | 404 |

/pruebas entrega la interfaz auxiliar y no forma parte del esquema OpenAPI. /docs y /openapi.json son la documentación generada. Los esquemas de entrada se expresan en Pydantic; las representaciones de salida se construyen como diccionarios y se corresponden con DTO del cliente. No se han declarado response_model tipados para todos los endpoints.

Ejemplo ilustrativo de solicitud de creación (precio no enviado por el cliente):

```http
POST /api/v1/pedidos
Content-Type: application/json
Authorization: Bearer [token_de_demo]
Idempotency-Key: demo-pedido-001
```

```json
{"articulos":[{"producto_id":1,"cantidad":2}]}
```

Ejemplo ilustrativo de respuesta HTTP 201:

```json
{
  "id": 10,
  "cliente_id": 1,
  "estado": "CONFIRMADO",
  "total": "379.80",
  "fecha": "2026-12-18T16:00:00+00:00",
  "articulos": [
    {"producto_id": 1, "cantidad": 2, "precio_unitario": "189.90"}
  ]
}
```

El identificador y la fecha son ejemplos, no datos de una ejecución registrada. Los campos monetarios se expresan como cadenas en JSON y se manejan con Decimal/Numeric en Python/PostgreSQL y BigDecimal para estimación de carrito Android.

Ejemplo de error 409:

```json
{"detail":"Existencias insuficientes para producto 1"}
```

FastAPI produce detail como texto para errores de dominio y una lista de errores estructurados para validación 422. No existe un formato universal de errores personalizado ni una política explícita de compatibilidad entre versiones. La versión de metadatos OpenAPI es 0.2.0 y las rutas comerciales llevan /api/v1.

### Entidades y relaciones

```mermaid
erDiagram
    CLIENTES ||--o{ PEDIDOS : realiza
    CATEGORIAS ||--o{ PRODUCTOS : agrupa
    PEDIDOS ||--o{ DETALLES_PEDIDO : contiene
    PRODUCTOS ||--o{ DETALLES_PEDIDO : referencia
    CLIENTES {
        int id PK
        string nombre
        string correo UK
        string hash_contrasena
        boolean activo
    }
    CATEGORIAS {
        int id PK
        string nombre UK
        boolean activa
    }
    PRODUCTOS {
        int id PK
        int categoria_id FK
        string nombre
        string marca
        string imagen_url
        string presentacion
        decimal precio
        int stock
        boolean activo
    }
    PEDIDOS {
        int id PK
        int cliente_id FK
        string estado
        decimal total
        string clave_idempotencia
        string huella_solicitud
        datetime fecha
    }
    DETALLES_PEDIDO {
        int id PK
        int pedido_id FK
        int producto_id FK
        int cantidad
        decimal precio_unitario
    }
```

Claves foráneas relacionan productos con categorías, pedidos con clientes y detalles con productos y pedidos. El correo único tiene índice; categorías tienen nombre único; la combinación cliente_id/clave_idempotencia es única. Se exige precio y stock no negativos y cantidad positiva, mediante restricciones CHECK. Los montos se almacenan como Numeric(12,2). Los detalles se sustituyen al editar y el precio se consulta de nuevo del catálogo; cancelar conserva el pedido y sus detalles. La versión actual no implementa una bitácora de versiones de cada detalle.

## 5. Seguridad, configuración y resiliencia

### Autenticación y autorización

El servicio usa PBKDF2-HMAC-SHA256 con sal aleatoria de 16 bytes y 600 000 iteraciones para contraseñas de los usuarios. verify_password compara el resultado con compare_digest. Tras el acceso correcto emite JWT HS256 con sub, iat y exp; vence a las dos horas. El servidor verifica la firma, la expiración y que el cliente esté activo; no confía en un cliente_id enviado por la aplicación. one_of_my_orders restringe la consulta por ID y propietario y devuelve 404 ante pedidos ajenos.

Los esquemas de entrada exigen identificadores positivos, cantidades de 1 a 10 000, entre uno y 50 artículos y ausencia de productos duplicados. El servidor valida inventario y determina el precio; la aplicación no controla el total definitivo.

### Configuración y secretos

DATABASE_URL y ABASTOCONECTA_SECRET_KEY proceden de variables del proceso. Se exige un secreto JWT de al menos 32 caracteres; la guía genera 32 bytes aleatorios codificados en 64 caracteres hexadecimales. No se incluye el archivo .env real, el entorno virtual ni una base de datos local en el directorio versionado. PostgreSQL usa un rol limitado, propietario de la base de laboratorio, sin privilegios de superusuario.

HTTP se autoriza en el emulador solo para 10.0.2.2 mediante configuración debug. En producción se requiere HTTPS y un dominio configurado, rotación de secretos, credenciales no ficticias, permisos más granulares y mecanismos de revocación/renovación.

### Comportamiento ante fallos

- FastAPI usa sesiones SQLAlchemy por solicitud y pool_pre_ping=True para comprobar conexiones al tomarlas del pool; no hay garantía de recuperación automática de transacciones ante caída del motor.
- La creación captura IntegrityError y busca un posible pedido ya registrado; si no coincide, responde 409. El rollback en reglas de pedidos revierte operaciones ante errores; errores de base de datos no controlados pueden producir 500. No existe un gestor global que traduzca todos los fallos de infraestructura a 503.
- OkHttp fija conexión en 10 s y lectura/escritura en 20 s; no habilita reintentos automáticos de conexión. Android maneja IOException, errores HTTP, sesión vencida y estado busy.
- Una confirmación conserva su UUID en memoria si hay fallo de transporte o un error 5xx de resultado incierto. Repetir desde el mismo estado permite consultar el pedido existente sin volver a descontar stock. La clave no sobrevive al cierre del proceso ni al logout. Después de un fallo ambiguo se debe revisar el historial antes de crear otro pedido.
- Si la operación concluye pero no se actualiza el catálogo, la interfaz informa la confirmación y solicita refrescar existencias.
- No hay rate limiting, timeouts SQL explícitos en PostgreSQL, breaker de dependencias, monitor de salud de DB, trazas distribuidas ni infraestructura redundante. Se requiere incorporarlos según el entorno de producción. El endpoint /health no es prueba de disponibilidad de la base.

## 6. Pruebas, limitaciones y mejoras

### Evidencia funcional

El 18 de diciembre de 2026 se comunicó una ejecución de pytest con Python 3.12.10: 8 passed, 1 warning, 19.78 s. Las pruebas con TestClient y SQLite temporal verifican catálogo, 404, autenticación, idempotencia, cálculo monetario, rollback, edición, cancelación, propietario, validación y artículos repetidos. La advertencia no hizo fallar la suite. No se trata de una prueba de concurrencia PostgreSQL.

Se verificaron 13 solicitudes HTTP reales del script probar_http.py contra Uvicorn local y PostgreSQL. El pedido de prueba termina CANCELADO y las existencias vuelven al valor inicial si el flujo concluye.

| Caso | HTTP esperado/observado en la ejecución comunicada |
| --- | --- |
| Estado | 200 |
| Login Ana | 200 |
| Catálogo | 200 |
| Crear pedido | 201 |
| Consultar | 200 |
| Modificar | 200 |
| Cancelar | 200 |
| Restituir inventario | 200 |
| Inventario insuficiente | 409 |
| Cantidad inválida | 422 |
| Mis pedidos | 200 |
| Login Luis | 200 |
| Pedido ajeno | 404 |

En el cliente Android se comprobó el flujo CRUD, búsqueda y filtros en el emulador. Las cuatro referencias de imagen devolvieron HTTP 200 y se mostraron visualmente. No se declaran pruebas Android automatizadas completas, pruebas con dos equipos físicos ni pruebas de carga. La prueba HTTP puede reproducirse con el script y Swagger UI; los comandos de instalación y prueba están en el README del backend.

### Plan de mejora

1. Migraciones con Alembic y separación de cuenta de migración y cuenta de ejecución; respaldos y restauraciones probadas.
2. HTTPS, gestión de secretos, tokens de corta duración con renovación y revocación, control de intentos de acceso y registro de auditoría.
3. Pruebas concurrentes reales en PostgreSQL para stock e idempotencia, medición de tiempos y comportamiento ante desconexión, incluidos deadlocks y reintentos controlados.
4. Añadir esquemas de salida Pydantic, códigos de error estables, pruebas de contrato y paginación del historial.
5. Almacenar la clave idempotente de confirmación de forma segura y durable, revisar el historial tras incertidumbre y agregar pruebas móviles de conectividad.
6. Optimizar imágenes y transferencias, implementar búsqueda paginada en servidor para catálogos grandes y una política de caché que no use stock obsoleto.
7. Incorporar imágenes reales verificadas y con permisos, revisión de accesibilidad, refinamiento de UI y pruebas de usabilidad.
8. Incorporar CI, métricas, registros estructurados, alertas y despliegue en un entorno HTTPS controlado.

## Conclusión

Implementé un servicio web REST que comunica un cliente Android desarrollado en Kotlin con un backend Python y PostgreSQL. El proyecto permite demostrar la interoperabilidad mediante HTTP/JSON, la separación de responsabilidades, la autenticación y la gestión transaccional de pedidos. Las pruebas realizadas sustentan la funcionalidad del prototipo en laboratorio; las limitaciones identificadas delimitan mejoras necesarias antes de un despliegue real.

## Fuentes del proyecto

Bedoya Restrepo, J. C. (2026). *AbastoConecta* (revisión funcional 92df2ed) [Código fuente y documentación]. GitHub. https://github.com/CamiloBR17/abastoconecta

Evidencia de desarrollo: historial Git, salida de pytest, reportes de probar_http.py y demostración del emulador en el entorno local. Los resultados indicados corresponden a las ejecuciones comunicadas; no representan validaciones independientes en infraestructura productiva.
