# AbastoConecta

**Servicio REST de preventa y abastecimiento B2B** · Proyecto integrador · UVM · Diciembre de 2026

Plataforma académica que permite a pequeños comercios consultar productos, gestionar un carrito y enviar pedidos a una distribuidora mediante una aplicación Android nativa. El servidor mantiene el catálogo, los precios, las existencias y los pedidos en PostgreSQL.

| Ficha técnica | Información |
| --- | --- |
| Autor | Juan Camilo Bedoya Restrepo |
| Asignatura | Tecnologías de construcción de servicios web |
| Institución | Universidad del Valle de México, Campus Guadalajara Sur |
| Repositorio | [CamiloBR17/abastoconecta](https://github.com/CamiloBR17/abastoconecta) |
| Estilo | REST sobre HTTP; JSON para datos |
| Versión API | 0.2.0; rutas de negocio /api/v1 |
| Entorno de prueba | http://127.0.0.1:8000 (Windows); http://10.0.2.2:8000 (emulador Android) |
| Estado | Prototipo académico funcional, no despliegue de producción |
| Revisión de código funcional | 92df2edbab2be1a463e62d94ee52b236e5c86827 |

## Alcance

- Autenticación y autorización por propietario de pedido.
- Catálogo de 30 productos en seis categorías, consulta individual, paginación, filtro de categorías y búsqueda local por nombre, marca y presentación.
- Carrito, creación, consulta, modificación y cancelación lógica de pedidos; ajuste transaccional de inventario y cálculo monetario centralizado.
- Cuatro ilustraciones de productos ficticios entregadas desde el servidor; 26 productos sin fotografía muestran un marcador.
- Historial de pedidos, estados y mensajes de error en Android.

Fuera del alcance: pagos reales, facturación, entregas, administración de usuarios y catálogo mediante API, recuperación de cuenta, notificaciones, publicación en tiendas y despliegue público.

## Arquitectura

```mermaid
flowchart LR
    U["Comercio<br/>Android nativo"] -->|"Acciones de interfaz"| V["Compose + ViewModel"]
    V --> R["Repository + Retrofit / OkHttp"]
    R -->|"HTTP / JSON"| A["FastAPI: routers"]
    A --> S["Pydantic + servicios + seguridad"]
    S --> ORM["SQLAlchemy / Psycopg"]
    ORM --> DB[("PostgreSQL")]
    U -->|"GET de imagen / Coil"| M["FastAPI: /media/productos"]
    M --> F[("Archivos PNG")]
```

La aplicación no se conecta directamente a la base. La API es el punto de integración y mantiene las reglas de negocio independientes del cliente.

## Arranque rápido

1. Clonar este repositorio (la cuenta debe tener acceso).
2. Instalar Python 3.12, PostgreSQL y Android Studio con SDK 37 y JDK de JetBrains 25 para la configuración Gradle del proyecto.
3. Crear el rol y la base de datos de demostración solamente si no existen.
4. Instalar dependencias y configurar en la terminal las variables DATABASE_URL y ABASTOCONECTA_SECRET_KEY.
5. Ejecutar el seed, la ampliación del catálogo y la importación multimedia.
6. Levantar Uvicorn localmente.
7. Abrir la carpeta android en Android Studio, sincronizar Gradle, arrancar un emulador y ejecutar app (debug).

**Instrucciones completas y comandos exactos:** [backend/README.md](backend/README.md). No se requiere Docker. No se incluye una base de datos preexistente ni archivos de credenciales.

Con el backend activo:

- [Estado de API](http://127.0.0.1:8000/health)
- [Swagger UI](http://127.0.0.1:8000/docs)
- [Contrato OpenAPI](http://127.0.0.1:8000/openapi.json)
- [Panel de pruebas en navegador](http://127.0.0.1:8000/pruebas)

Cuentas **exclusivas para demostración local**: ana@ejemplo.test y luis@ejemplo.test; contraseña de ambas: Demo12345!. No utilizar estas cuentas ni HTTP sin cifrar en producción.

## Estructura

| Ruta | Responsabilidad |
| --- | --- |
| backend/app/main.py | Composición de la API, rutas principales y archivos estáticos |
| backend/app/routers/ | Controladores HTTP y dependencias |
| backend/app/schemas.py | Validación de entradas |
| backend/app/services/ | Reglas de acceso, catálogo y pedidos |
| backend/app/models.py | Entidades relacionales y restricciones |
| backend/app/database.py | Motor y sesiones SQLAlchemy |
| backend/app/security.py | PBKDF2, JWT y usuario autenticado |
| backend/app/seed.py | Datos base de prueba |
| backend/ampliar_catalogo.py | Ampliación a 30 productos |
| backend/gestionar_fotografias.py | Importación y registro de imágenes |
| backend/tests/test_api.py | Ocho pruebas automatizadas |
| backend/probar_http.py | Trece solicitudes HTTP de integración |
| android/ | Cliente móvil nativo Kotlin, Compose y MVVM práctico |
| design/fotografias/ | Ilustraciones originales de demostración |
| docs/ | Contrato, créditos, documentación técnica y preparación de defensa |

## Validación y resultados

- 8/8 pruebas automatizadas aprobadas en Windows con Python 3.12.10 y SQLite aislada; última ejecución comunicada: 19.78 s, una advertencia de deprecación, sin fallos.
- 13/13 solicitudes HTTP verificadas contra el backend local con PostgreSQL, incluyendo restitución de existencias y rechazo de acceso a pedidos ajenos.
- Android en emulador comprobado con el flujo de creación, consulta, edición y cancelación; catálogo y búsqueda comprobados.
- 4/4 rutas multimedia devolvieron HTTP 200 y las cuatro ilustraciones se visualizaron en el emulador.

Estas comprobaciones son de laboratorio. No constituyen pruebas de carga, auditoría de seguridad completa ni certificación de disponibilidad.

## Metodología y control de versiones

Desarrollo individual e incremental, priorizando contrato REST y persistencia, autenticación, reglas de pedidos, arquitectura modular, cliente móvil y experiencia comercial. Se utilizaron ramas feature/configuracion, feature/arquitectura-modular, feature/android-base, feature/android-comercial y feature/experiencia-comercial, commits descriptivos y pruebas de regresión antes de integrar en main.

## Documentación

- [Instalación y ejecución](backend/README.md)
- [Informe técnico: alcance, arquitectura, contrato, seguridad y pruebas](docs/INFORME_TECNICO.md)
- [Contrato OpenAPI conservado](docs/openapi.json)
- [Créditos de imágenes](docs/creditos_fotografias.csv)
- [Guía de exposición y defensa](docs/DEFENSA.md)

## Limitaciones

Las ilustraciones de Marca Demo son imágenes generadas con IA, no fotografías reales. Las marcas y las cantidades restantes son datos de demostración; no implican relación comercial. No hay pasarela de pagos, servicio externo obligatorio, caché distribuida ni migraciones versionadas. Se requiere HTTPS, pruebas de concurrencia, gestión de secretos y observabilidad para un entorno productivo.

## Incremento V2.06 (pendiente de validación local)
Favoritos durante la sesión, recompra que agrega artículos disponibles al carrito sin confirmar automáticamente, revisión detallada antes de confirmar y cálculo del total por identificador de producto. Ejecutar las pruebas Android y backend antes de publicar.
