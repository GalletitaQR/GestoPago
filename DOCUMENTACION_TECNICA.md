# Documentación Técnica: Sistema de Gestión Bancaria y Autenticación JWT

## 1. Visión General del Proyecto
Esta solución fue desarrollada en **Java 17** con **Spring Boot 3.3.6** para permitir a los ejecutivos de una institución financiera registrar clientes personas físicas, asignando automáticamente una cuenta bancaria única y un usuario de acceso autenticado mediante JWT.

---

## 2. Diagrama Entidad-Relación (ERD)

```mermaid
erDiagram
    CLIENTES ||--|| DOMICILIOS : "posee (1:1)"
    CLIENTES ||--o{ CUENTAS : "tiene (1:N)"
    CLIENTES ||--|| USUARIOS : "asociado (1:1)"

    CLIENTES {
        bigint id PK
        string nombre
        string segundo_nombre
        string apellido_paterno
        string apellido_materno
        date fecha_nacimiento
        string curp UK
        string rfc UK
        string sexo
        string nacionalidad
        string estado_civil
        string correo UK
        string telefono_movil
        string telefono_alternativo
        string ocupacion
        string empresa
        decimal ingreso_mensual
        boolean activo
        timestamp fecha_creacion
        timestamp fecha_actualizacion
    }

    DOMICILIOS {
        bigint id PK
        bigint cliente_id FK,UK
        string calle
        string numero_exterior
        string numero_interior
        string colonia
        string municipio
        string estado
        string codigo_postal
        string pais
    }

    CUENTAS {
        bigint id PK
        bigint cliente_id FK
        string numero_cuenta UK
        decimal saldo
        string estatus
        timestamp fecha_creacion
        timestamp fecha_actualizacion
    }

    USUARIOS {
        bigint id PK
        bigint cliente_id FK,UK
        string correo UK
        string password
        boolean activo
        timestamp fecha_creacion
        timestamp fecha_actualizacion
    }
```

---

## 3. Requerimientos Implementados por Rama Feature

| Rama Feature | Requerimiento Funcional | Descripción / Resumen de Implementación |
| :--- | :--- | :--- |
| `feature/01-registro-cliente` | **1. Registro de Cliente** | Registro completo en cinco pasos con validación en vivo, CURP sugerida a partir de datos personales, catálogo de ocupaciones y consulta de países/códigos postales. El CP acepta de 2 a 12 caracteres internacionalmente; México conserva su formato de cinco dígitos. |
| `feature/02-creacion-cuenta` | **2. Creación Automática de Cuenta** | Creación automática de cuenta bancaria única (prefijo `7420` + 10 dígitos aleatorios), saldo inicial $0.00 (no negativo) y estatus `ACTIVA`. |
| `feature/03-consulta-informacion` | **3. Consulta de Información** | Endpoints para consultar clientes por ID, CURP, RFC, Correo, Número de Cuenta, clientes activos y filtrado por rango de fechas. |
| `feature/04-actualizacion-informacion` | **4. Actualización de Información** | Permite actualizar datos personales, contacto, domicilio y empleo. Bloquea estrictamente modificaciones a `CURP`, `RFC` y `numeroCuenta`. |
| `feature/05-baja-logica` | **5. Baja Lógica** | Marca el cliente como `activo = false` y en cascada desactiva sus cuentas (`INACTIVA`) y su usuario de acceso (`activo = false`). |
| `feature/06-creacion-usuario` | **6. Creación Automática de Usuario** | Generación de usuario usando el correo del cliente. Cifrado de contraseña con **BCrypt** y validación de complejidad (8+ chars, mayúscula, minúscula, número y carácter especial). |
| `feature/07-autenticacion-jwt` | **7. Inicio de Sesión (Login)** | Generación y validación de tokens JWT mediante `POST /auth/login`. Integración de filtro de seguridad `JwtAuthenticationFilter` en `SecurityConfig`. |
| `feature/08-compra-gestopago` | **8. Flujo Transaccional de Compra GestoPago** | Validación previa (sesión, cuenta activa, saldo suficiente), 2FA por correo electrónico (PIN 6 dígitos en Redis/memoria), token Bearer GestoPago, firma/cifrado AES (CBC/PKCS5Padding), comunicación con `sendTx.do` y débito de cuenta bancaria. |

El PWA obtiene el catálogo de países desde CountriesNow y consulta códigos postales con Zippopotam.us. El resultado postal sugiere estado, municipio/localidad y colonia; el usuario puede corregir esos campos. La CURP calculada es una sugerencia: la homoclave oficial debe verificarse con RENAPO.

El PWA ofrece un catálogo de montos estimados para el ingreso mensual. Las respuestas de pago rechazado incluyen la razón, el UPC de la operación, el producto y su leyenda descriptiva; el UPC se envía al proveedor y se conserva en el registro de la transacción.

---

## 4. Catálogo de Endpoints de la API REST (Control por Banderas en Request Body)

Por directrices de seguridad contra vulnerabilidades IDOR, la API no expone identificadores en la ruta (`@PathVariable`). Toda operación se gestiona mediante el cuerpo (`@RequestBody`) evaluando el atributo `bandera`:

### Autenticación (`/auth`)
- `POST /auth/login`: Valida correo y contraseña y crea un reto temporal; no devuelve JWT en esta etapa. Para nuevos usuarios también devuelve `provisioningUri` para registrar Google Authenticator.
- `POST /auth/2fa/verificar`: Recibe `challengeId` y el código TOTP de seis dígitos. Al validarlo, completa el alta del segundo factor (primer acceso) y devuelve el JWT Bearer dentro de `GenericDataResponse<LoginResponseDto>`, salvo que haya una sesión activa.
- `POST /auth/sesion/reemplazar`: Recibe `challengeId` después de que se validó el TOTP y solo tras confirmación del usuario revoca la sesión anterior y entrega un token nuevo.
- `POST /auth/logout`: Revoca el JWT de la sesión activa; el filtro rechaza tokens revocados o reemplazados.

El secreto TOTP se persiste cifrado con AES-GCM; la clave deriva de `JWT_SECRET`, que debe configurarse aleatoriamente (mínimo 64 caracteres) y mantenerse estable entre reinicios y despliegues. El backend no inicia si el secreto falta o es demasiado corto. Los retos y sesiones se guardan en Redis con respaldo local para modo de desarrollo. Para ejecutar varias instancias se requiere Redis disponible. La migración `V7__add_totp_two_factor.sql` agrega los campos de enrolamiento a `usuarios`.

### Clientes (`/clientes`)
- `POST /clientes`: Registro de cliente con Bean Validation (Retorna HTTP 201 y `GenericDataResponse<ClienteResponseDto>`).
- `POST /clientes/consultar`: Consulta unificada mediante `ClienteConsultaRequest`:
  - **Bandera 1:** Por ID (`id` requerido).
  - **Bandera 2:** Por CURP (`curp` requerido).
  - **Bandera 3:** Por RFC (`rfc` requerido).
  - **Bandera 4:** Por Correo Electrónico (`correo` requerido).
  - **Bandera 5:** Por Número de Cuenta (`numeroCuenta` requerido).
  - **Bandera 6:** Clientes Activos.
  - **Bandera 7:** Rango de Fechas (`fechaInicio`, `fechaFin`).
  - **Bandera 8:** Todos los clientes.
- `PUT /clientes/actualizar`: Actualización mediante `ClienteActualizaRequest`:
  - **Bandera 1:** Actualización general (datos personales, contacto y domicilio).
  - **Bandera 2:** Actualización laboral y de ingresos. *(Bloquea explícitamente CURP, RFC y No. Cuenta)*.
- `PUT /clientes/eliminar`: Baja lógica mediante `ClienteEliminaRequest` (`bandera = 1`). Desactiva cliente, cuentas y usuario asociado.

### Cuentas (`/cuentas`)
- `POST /cuentas/consultar`: Consulta mediante `CuentaConsultaRequest`:
  - **Bandera 1:** Detalle por Número de Cuenta.
  - **Bandera 2:** Consulta únicamente de Saldo.
  - **Bandera 3:** Cuentas Activas.

### Usuarios (`/usuarios`)
- `POST /usuarios`: Creación / Registro de nuevo usuario mediante `UsuarioCrearRequest`:
  - Requiere `clienteId`, `correo` y `password` (validación de fortaleza y BCrypt).
  - Protege campos controlados por el servidor (`id`, `fechaCreacion`, `fechaActualizacion`).
- `POST /usuarios/consultar`: Endpoint único de consulta mediante `UsuarioConsultaRequest`:
  - **Búsqueda Dinámica Multicriterio:** Permite combinar filtros opcionales en el cuerpo (`id`, `clienteId`, `correo`, `activo`, `fechaCreacionDesde`, `fechaCreacionHasta`) utilizando Spring Data JPA `Specification`.
  - **Banderas Heredadas:** Soporta `bandera = 1` (ID con caché Redis), `bandera = 2` (Correo) y `bandera = 3` (Todos).
- `PUT /usuarios/actualizar`: Actualización mediante `UsuarioActualizaRequest`:
  - Actualización directa de datos (`correo`, `activo`, o contraseña) recibiendo `id` en el cuerpo (sin `@PathVariable`).
  - Soporta banderas `bandera = 1` (Contraseña) y `bandera = 2` (Estado activo).
- `PUT /usuarios/eliminar`: Baja lógica mediante `UsuarioEliminaRequest` recibiendo `id` y `motivo` en el cuerpo.

### Consulta de Personas (`/api/v1/personas`)
- `POST /api/v1/personas/consultar`: Consulta mediante `PersonaConsultaRequest`:
  - **Bandera 1:** Por ID (lectura en Redis con respaldo en PostgreSQL).
  - **Bandera 2:** Por Username.
- `POST /api/v1/personas/cache/limpiar`: Invalidación de caché mediante `PersonaCacheRequest`:
  - **Bandera 1:** Limpiar caché de persona por ID.

### Transacciones y Compra GestoPago (`/api/gestopago/compra`)
- `POST /api/gestopago/compra/solicitar-pin`: Genera y envía un PIN de autorización (2FA) de 6 dígitos al correo electrónico del usuario registrado, con vigencia de 5 minutos (almacenado en Redis con respaldo en memoria).
- `POST /api/gestopago/compra/ejecutar`: Ejecución del flujo transaccional de compra/pago de servicio:
  - **Paso 1:** Valida la sesión activa, estado activo de la cuenta bancaria, suficiencia de saldo y valida el PIN de 2FA.
  - **Paso 2:** Obtiene y/o renueva el token Bearer vigente de GestoPago.
  - **Paso 3:** Genera la firma/cifrado de seguridad mediante algoritmo AES en modo CBC con padding PKCS5Padding (`AesEncryption`).
  - **Paso 4:** Envía la transacción a `POST /sistema/service/sendTx.do`, debita el monto de la cuenta bancaria tras respuesta favorable y registra la auditoría.
- `POST /api/gestopago/compra/historial`: Consulta el historial de transacciones registradas para un número de cuenta.

### Cliente Flutter web y móvil

El proyecto independiente `..\pwa_prueba\` (hermano del backend) genera una misma aplicación Flutter para web/PWA, Android e iOS. Inicia en la ruta `/login` y enlaza el registro con `POST /clientes`; el backend crea cliente, cuenta y usuario. Consume directamente `/auth/login`, `/auth/2fa/verificar`, `/api/gestopago/getProductList` y las rutas de compra e historial descritas arriba. La URL base del backend es configurable en el formulario de acceso; web usa `http://localhost:8080` como valor inicial y el emulador Android usa `http://10.0.2.2:8080`.

Para ejecutarlo desde la carpeta del backend: `cd ..\pwa_prueba`, `flutter pub get`, `flutter run -d chrome` o `flutter run -d android`. Para crear los archivos web de producción: `flutter build web`. En producción, sirve la PWA y el backend por HTTPS y ajusta `APP_CORS_ALLOWED_ORIGINS` al origen web exacto.

---

## 5. Script de Creación de Base de Datos SQL

El script de creación de la base de datos se encuentra ubicado en:
- `src/main/resources/db/schema_banco.sql`
- Migración Flyway: `src/main/resources/db/migration/V4__create_banco_tables.sql`
- Migración Flyway Transacciones: `src/main/resources/db/migration/V5__create_gestopago_transacciones.sql`

---

## 6. Pruebas Unitarias e Integración
Se implementaron suites de prueba exhaustivas con JUnit 5 y Mockito:
- `ClienteServiceTest`: Pruebas de registro, mayoría de edad, duplicidad de CURP/RFC/Correo, restricción de modificación de CURP y baja lógica.
- `CuentaServiceTest`: Pruebas de generación de cuenta única y consulta de cuentas/saldo.
- `UsuarioServiceTest`: Pruebas de cifrado BCrypt, validación de fortaleza de contraseña y cambio de contraseña.
- `AuthServiceTest`: Pruebas de autenticación JWT, usuarios inactivos y credenciales inválidas.
- `AesEncryptionTest`: Pruebas de cifrado y descifrado AES CBC PKCS5Padding con llaves de 128 y 256 bits e IVs Base64.
- `PinAutorizacionServiceTest`: Pruebas de generación de PIN, validación exitosa, expiración e intento con código incorrecto.
- `GestoPagoCompraServiceTest`: Pruebas completas del flujo de compra (éxito, saldo insuficiente, cuenta inactiva, PIN inválido y fallo de proveedor externo).
- `GestoPagoCompraControllerTest`: Pruebas de integración web para endpoints de solicitud de PIN y ejecución de compra.

---
