# Plan de Aplicación de Escritorio — Rust + Tauri

**Proyecto:** Ecosistema multimedia local (CureStream)  
**Componente:** Aplicación de escritorio (Rust + Tauri + React)  
**Versión del plan:** 1.0  
**Estado:** Planificación — Fase 3  
**Fecha:** diciembre 2026

---

## 1. Objetivo y alcance

Desarrollar una aplicación de escritorio para Windows que permita al usuario explorar sus bibliotecas multimedia, ver fichas de películas y series, reproducir contenido y sincronizar el progreso de reproducción con el servidor Jellyfin, todo dentro de la red local.

La aplicación se desarrolla en el portátil y se utiliza principalmente en el PC donde está instalado Jellyfin. Debe ser **desacoplada del servidor**: se conecta a Jellyfin mediante su API REST y puede configurarse para apuntar a cualquier IP de la red local (incluido el futuro NAS).

### Alcance de la primera versión (v1.0)

| Incluido | No incluido (posterior) |
|----------|-------------------------|
| Explorar bibliotecas de películas y series | Gestión de subtítulos |
| Ver ficha básica de película/serie (título, sinopsis, portada, año, último capítulo visto) | Biblioteca de música |
| Reproducir contenido (streaming) con controles básicos (volumen, adelante/atrás, siguiente/anterior, pantalla completa) | Descarga para visualización offline |
| Configuración del servidor (IP, puerto, guardar conexión) | Múltiples perfiles de usuario |
| Autenticación con un único usuario (apiKey de Jellyfin) | Autenticación OAuth / múltiples usuarios |
| Sincronización de progreso (último capítulo visto, continuar reproducción) | Modo offline avanzado con descarga |
| Modo offline limitado (mensaje de desconexión, último estado en caché) | |

---

## 2. Requisitos funcionales

| ID | Requisito | Prioridad |
|----|-----------|-----------|
| DESK-F01 | Permitir configurar la dirección IP y puerto del servidor Jellyfin. | Imprescindible |
| DESK-F02 | Autenticar al usuario contra Jellyfin y obtener un token de sesión (`apiKey`). | Imprescindible |
| DESK-F03 | Listar bibliotecas disponibles y su contenido (películas, series). | Imprescindible |
| DESK-F04 | Mostrar ficha básica de película y serie con portada, sinopsis, año y último capítulo visto. | Imprescindible |
| DESK-F05 | Iniciar reproducción de contenido mediante el stream de Jellyfin. | Imprescindible |
| DESK-F06 | Controlar reproducción: reproducir/pausar, volumen, adelante/atrás, siguiente episodio, episodio anterior, pantalla completa. | Imprescindible |
| DESK-F07 | Registrar y sincronizar progreso de reproducción (posición, visto/no visto, último capítulo). | Imprescindible |
| DESK-F08 | Detectar pérdida de conexión con el servidor y mostrar estado de desconexión. | Imprescindible |
| DESK-F09 | Mostrar estados de carga, error y ausencia de resultados. | Imprescindible |
| DESK-F10 | Exportar paquete de diagnóstico con logs de la aplicación. | Imprescindible |

---

## 3. Requisitos no funcionales

| ID | Requisito | Criterio |
|----|-----------|----------|
| DESK-NF01 | Desacoplamiento | No depende de que Jellyfin esté en el mismo equipo. Se configura la IP del servidor. |
| DESK-NF02 | Identidad visual | Interfaz propia con colores pasteles (rosa, celeste, crema, blanco, lavanda), componentes reutilizables y animaciones cuidadas. |
| DESK-NF03 | Diseño adaptable | Interfaz usable en diferentes resoluciones de pantalla (portátil y monitor de PC). |
| DESK-NF04 | Diagnóstico | Logs estructurados en JSON, UTC, niveles TRACE/DEBUG/INFO/WARN/ERROR, IDs de correlación, exportación de diagnóstico. |
| DESK-NF05 | Seguridad | No almacenar contraseñas ni tokens en logs. Almacenamiento seguro del `apiKey`. |
| DESK-NF06 | Portabilidad del ejecutable | Empaquetado como instalador de Windows que se puede trasladar del portátil al PC. |
| DESK-NF07 | Rendimiento | Reproducción fluida, interfaz responsiva sin bloqueos en el hilo principal. |

---

## 4. Arquitectura propuesta

### 4.1 Diagrama de arquitectura (Tauri)

```mermaid
graph TB
    subgraph App "Aplicación de Escritorio (Windows)"
        subgraph Frontend "Frontend (React + TypeScript + Vite)"
            UI[Capa de UI - Sistema de diseño propio]
            State[Gestión de estado - Zustand / Context]
            Router[Navegación - React Router]
            Player[Reproductor multimedia embebido]
            Diag[Panel de diagnóstico]
        end

        subgraph Tauri "Capa Tauri (Rust)"
            Core[Core de Tauri]
            Commands[Comandos Rust expuestos al frontend]
            HTTPClient[Cliente HTTP hacia Jellyfin]
            Storage[Almacenamiento local seguro]
            Log[Sistema de logs Rust]
            Updater[Actualizador de la aplicación]
        end
    end

    subgraph LAN "Red Local"
        JF[Servidor Jellyfin - API REST puerto 8096]
    end

    UI --> State
    State --> Commands
    Commands --> HTTPClient
    HTTPClient -->|HTTP REST| JF
    Storage -->|apiKey, configuración| Commands
    Log -->|archivos JSON| Storage
    Player --> HTTPClient
    Diag --> Log
```

### 4.2 Capas y responsabilidades

| Capa | Tecnología | Responsabilidades |
|------|------------|-------------------|
| Frontend | React + TypeScript | Interfaz de usuario, navegación, visualización de bibliotchas, fichas, reproductor, estados de carga/error. |
| Gestión de estado | Zustand (o React Context) | Estado global: sesión, configuración del servidor, biblioteca actual, progreso de reproducción. |
| Backend Tauri | Rust | Comandos expuestos al frontend, cliente HTTP hacia Jellyfin, almacenamiento seguro de configuración, logs, actualizaciones. |
| Comunicación | fetch / tauri-http | Peticiones REST a Jellyfin, autenticación, manejo de errores de red. |
| Almacenamiento local | Tauri store / SQL Lite opcional | `apiKey`, IP del servidor, preferencias de usuario, caché de última sesión. |
| Logs | `tracing` + `tracing-json` | Logs estructurados en JSON, rotación, niveles, filtrado de secretos. |

---

## 5. Tecnologías y dependencias

### 5.1 Backend (Rust + Tauri)

| Dependencia | Propósito |
|-------------|-----------|
| Tauri 2.x | Framework para aplicaciones de escritorio con Rust y frontend web. |
| Rust 1.8x | Lenguaje del backend. |
| serde / serde_json | Serialización y deserialización de JSON. |
| reqwest | Cliente HTTP asíncrono para llamadas a la API de Jellyfin. |
| tracing | Sistema de logs estructurado. |
| tracing-subscriber | Formateo y envío de logs a consola y archivo. |
| tauri-plugin-log | Plugin de logs de Tauri (opcional, según arquitectura propia). |
| tauri-plugin-updater | Actualizaciones automáticas de la aplicación. |
| tauri-plugin-store | Almacenamiento de configuración local (clave-valor). |

### 5.2 Frontend (React)

| Dependencia | Propósito |
|-------------|-----------|
| React 18+ | Interfaz de usuario. |
| TypeScript | Tipado estático. |
| Vite | Construcción y servidor de desarrollo. |
| React Router | Navegación entre pantallas. |
| Zustand | Gestión de estado ligera. |
| Axios o fetch | Llamadas HTTP (puede delegarse en comandos Tauri). |
| Framer Motion o CSS transitions | Animaciones y transiciones. |
| Tailwind CSS | Utilidades de estilo (para construir el sistema de diseño propio). |
| Lucide React | Iconografía. |

### 5.3 Reproductor multimedia

Se evaluará en desarrollo, pero la opción preferida para v1.0 es un reproductor basado en **HTML5 `<video>` dentro de la webview de Tauri**, alimentado por la URL de stream de Jellyfin, con controles personalizados construidos con React. Esto evita depender de códecs nativos complejos en la primera versión y delega la transcodificación (si es necesaria) a Jellyfin.

---

## 6. Estructura de directorios

```
cure-stream-desktop/
├── src-tauri/                 # Backend Rust
│   ├── src/
│   │   ├── main.rs            # Punto de entrada Tauri
│   │   ├── commands.rs        # Comandos expuestos al frontend
│   │   ├── http_client.rs     # Cliente hacia Jellyfin
│   │   ├── storage.rs         # Almacenamiento seguro local
│   │   ├── logger.rs          # Configuración de logs (tracing)
│   │   ├── updater.rs         # Lógica de actualización
│   │   └── models.rs          # Modelos compartidos (DTOs)
│   ├── Cargo.toml
│   └── tauri.conf.json        # Configuración de Tauri
├── src/                       # Frontend React
│   ├── components/            # Componentes reutilizables (sistema de diseño)
│   │   ├── ui/                # Primitivos (Botón, Tarjeta, Input, Badge)
│   │   ├── media/             # Tarjetas de película/serie, reproductor
│   │   └── layout/            # Sidebar, barra superior, contenedores
│   ├── pages/                 # Pantallas (Login, Biblioteca, Detalle, Reproducción, Diagnóstico)
│   ├── hooks/                 # Hooks personalizados (useJellyfin, useAuth, usePlayback)
│   ├── services/              # Servicios de API (adaptadores hacia comandos Tauri)
│   ├── store/                 # Estado global (Zustand)
│   ├── router/                # Configuración de rutas
│   ├── styles/                # Tokens de diseño (colores, tipografía, espaciado)
│   ├── utils/                 # Utilidades (formateo, máscara de secretos)
│   └── main.tsx               # Punto de entrada React
├── dist/                      # Build del frontend (generado)
├── package.json
├── tauri.conf.json
└── README.md
```

---

## 7. Flujos de funcionamiento

### 7.1 Flujo de autenticación y configuración inicial

```mermaid
sequenceDiagram
    participant U as Usuario
    participant UI as Frontend (React)
    participant CMD as Comandos Tauri (Rust)
    participant JF as Jellyfin API

    U->>UI: Ingresa IP y puerto del servidor
    UI->>CMD: save_server_config(ip, port)
    CMD->>CMD: Validar conectividad con Jellyfin
    CMD-->>UI: Resultado validación
    U->>UI: Ingresa usuario y contraseña
    UI->>CMD: authenticate(username, password)
    CMD->>JF: POST /Users/AuthenticateByName
    JF-->>CMD: Token de acceso (apiKey)
    CMD->>CMD: Guardar apiKey de forma segura (no en logs)
    CMD-->>UI: Autenticación exitosa
    UI->>UI: Mostrar biblioteca principal
```

### 7.2 Flujo de reproducción y progreso

```mermaid
sequenceDiagram
    participant U as Usuario
    participant UI as Frontend (React)
    participant CMD as Comandos Tauri (Rust)
    participant JF as Jellyfin API

    U->>UI: Selecciona película o episodio
    UI->>CMD: get_playback_url(itemId)
    CMD->>JF: GET /Items/{id}/PlaybackInfo (con apiKey)
    JF-->>CMD: URL de stream
    CMD-->>UI: URL de stream
    UI->>UI: Mostrar reproductor con controles personalizados
    U->>UI: Pausa / cierra reproducción
    UI->>CMD: save_progress(itemId, position, played)
    CMD->>JF: POST /Sessions/{id}/Progress
    JF-->>CMD: OK
    CMD-->>UI: Progreso guardado
```

---

## 8. Comunicación con los demás componentes

La aplicación se comunica únicamente con **Jellyfin** mediante su API REST sobre HTTP (puerto 8096) dentro de la LAN.

| Acción | Endpoint Jellyfin | Método | Autenticación |
|--------|-------------------|--------|---------------|
| Info del servidor | `/System/Info` | GET | Opcional |
| Autenticación | `/Users/AuthenticateByName` | POST | Credenciales en body |
| Listar bibliotecas | `/Users/{userId}/Items` | GET | `apiKey` |
| Detalle de ítem | `/Items/{id}` | GET | `apiKey` |
| Info de reproducción | `/Items/{id}/PlaybackInfo` | GET | `apiKey` |
| Stream de vídeo | `/Items/{id}/Video/stream` | GET | `apiKey` |
| Guardar progreso | `/Sessions/{id}/Progress` | POST | `apiKey` |
| Último contenido visto | `/Users/{userId}/Views/Latest` | GET | `apiKey` |

**Regla de desacoplamiento:** El frontend nunca llama directamente a la API desde el navegador si se puede evitar; todas las peticiones pasan por comandos Tauri en Rust, lo que centraliza logs, manejo de errores y almacenamiento de tokens.

---

## 9. Gestión de errores y logs (prioridad máxima)

### 9.1 Formato de logs estructurado

Todos los logs del backend Rust y del frontend React seguirán este esquema:

```json
{
  "timestamp": "2026-12-27T10:15:30.123Z",
  "level": "INFO",
  "component": "tauri.backend",
  "version": "1.0.0",
  "sessionId": "sess_abc123",
  "operationId": "op_auth_001",
  "correlationId": "corr_xyz789",
  "message": "Autenticación exitosa contra Jellyfin",
  "details": {
    "server": "192.168.1.50:8096",
    "userId": "user_123"
  },
  "durationMs": 340,
  "result": "success"
}
```

### 9.2 Niveles de severidad

| Nivel | Uso en la aplicación de escritorio |
|-------|------------------------------------|
| TRACE | Entrada/salida de comandos Tauri, peticiones HTTP internas |
| DEBUG | Parámetros de peticiones (sin secretos), cambios de estado de UI |
| INFO | Inicio de app, autenticación exitosa, biblioteca cargada, progreso guardado |
| WARN | Servidor lento, intento de reconexión, caché utilizado por desconexión |
| ERROR | Fallo de autenticación, error de red, fallo de reproducción, excepción no controlada |

### 9.3 Campos obligatorios

`timestamp`, `level`, `component`, `version`, `sessionId`, `operationId`, `correlationId`, `message`, `details`, `durationMs`, `result`, `error` (opcional, solo si hay fallo).

### 9.4 Filtrado de secretos

- Nunca registrar `apiKey`, contraseñas, tokens de sesión completos.
- Si se necesita registrar un token para diagnóstico, mostrar solo los últimos 4 caracteres precedidos de asteriscos (`****1234`).
- No registrar rutas de archivos personales ni nombres de contenido privado a menos que sea estrictamente necesario para reproducir un error y esté bajo consentimiento.

### 9.5 Almacenamiento y rotación

- Los logs se escriben en archivos locales dentro del directorio de datos de la aplicación (por ejemplo, `%APPDATA%\CureStream\logs\`).
- Rotación por tamaño (máximo 50 MB por archivo) y por día.
- Retención configurable (por defecto 30 días).
- Los logs antiguos se comprimen y se eliminan tras el período de retención.

### 9.6 Exportación de diagnóstico

Desde la sección de diagnóstico de la aplicación, el usuario podrá exportar un ZIP que contenga:
- Logs de los últimos 7 días.
- Configuración no sensible (IP del servidor, puerto, versión de la app).
- Resultado del último health check al servidor.
- Información de versión de Tauri, Rust y React.

### 9.7 Panel de diagnóstico dentro de la app

Pantalla dedicada que muestra:
- Estado de conexión con Jellyfin (conectado / desconectado / error).
- Última hora de sincronización exitosa.
- Últimos errores registrados (sin secretos).
- Botón para reintentar conexión.
- Botón para exportar paquete de diagnóstico.

### 9.8 Ejemplo de registro de error

```json
{
  "timestamp": "2026-12-27T10:18:02.451Z",
  "level": "ERROR",
  "component": "tauri.backend.http_client",
  "version": "1.0.0",
  "sessionId": "sess_abc123",
  "operationId": "op_stream_movie_001",
  "correlationId": "corr_xyz789",
  "message": "No se pudo obtener la URL de reproducción",
  "details": {
    "itemId": "12345",
    "server": "192.168.1.50:8096",
    "httpStatus": 404,
    "endpoint": "/Items/12345/PlaybackInfo"
  },
  "durationMs": 1200,
  "result": "failure",
  "error": {
    "code": "ITEM_NOT_FOUND",
    "exception": "reqwest::Error",
    "stack": "..."
  }
}
```

---

## 10. Seguridad

### 10.1 Almacenamiento de credenciales

- El `apiKey` de Jellyfin se almacena localmente usando el almacén seguro del sistema (Tauri store con cifrado opcional, o credenciales de Windows).
- Nunca se guarda la contraseña del usuario en disco; solo el token obtenido tras autenticarse.
- Los tokens no se escriben en logs.

### 10.2 Comunicación

- En v1.0: solo HTTP dentro de la LAN. No HTTPS (no se requiere acceso remoto).
- Si en el futuro se añade acceso remoto, se evaluará HTTPS con certificados locales o túnel.

### 10.3 Validación de entradas

- Validar que la IP del servidor tenga formato correcto antes de intentar conexión.
- Validar que el puerto esté en rango 1-65535.

---

## 11. Estrategia de pruebas

| Tipo | Descripción | Alcance |
|------|-------------|---------|
| Unitarias | Funciones puras de Rust (formateo, máscara de secretos, utilidades). | Backend |
| Unitarias | Componentes React isolados (tarjetas, botones, reproductor). | Frontend |
| Integración | Comandos Tauri ↔ API de Jellyfin (mockeada). | Backend + comunicación |
| Integración | Flujo completo: autenticación → lista → reproducción → progreso. | App completa |
| Interfaz (UI) | Flujos de navegación, estados de carga, pantallas de error. | Frontend |
| E2E | Instalación del .exe, configuración de servidor, reproducción de contenido. | App completa en Windows |

**Herramientas sugeridas:** `cargo test` (Rust), Vitest o Jest + React Testing Library (frontend), Tauri `e2e` con playwright o similar.

---

## 12. Instalación y configuración

### 12.1 Desarrollo (portátil)

1. Instalar Rust (rustup) y las herramientas de compilación para Windows.
2. Instalar Node.js (ya disponible en el entorno).
3. Clonar el repositorio.
4. Ejecutar `npm install` en el frontend y `cargo build` en el backend.
5. Ejecutar `tauri dev` para desarrollo con recarga en caliente.

### 12.2 Empaquetado para Windows (PC de uso)

1. Ejecutar `tauri build` para generar el instalador MSI o EXE.
2. Transferir el instalador al PC donde está Jellyfin.
3. Instalar la aplicación.
4. Al ejecutar por primera vez, configurar la IP y puerto del servidor Jellyfin (puede precompilarse si se conoce de antemano).
5. Autenticarse con el usuario de Jellyfin.

### 12.3 Precompilación de configuración

Si se sabe que la app se usará siempre en el mismo PC con Jellyfin, la IP y el puerto pueden incluirse en el instalador o en un archivo de configuración embebido, evitando que el usuario los introduzca manualmente. Esto se controla mediante una opción en el lanzador de despliegue (ver documento de portabilidad).

---

## 13. Mantenimiento y actualizaciones

### 13.1 Actualizaciones de la aplicación

- Se utilizará `tauri-plugin-updater` para comprobar actualizaciones desde un repositorio o servidor privado.
- Las actualizaciones se descargan e instalan silenciosamente o con notificación al usuario, según preferencia.
- Cada versión lleva un número semántico (ej. `1.0.0`) que se registra en los logs.

### 13.2 Actualización de la configuración del servidor

- Si la IP del servidor Jellyfin cambia (por ejemplo, al migrar al NAS), el usuario puede actualizarla desde la pantalla de configuración sin reinstalar la aplicación.

### 13.3 Copias de seguridad

- La configuración local (IP, token, preferencias) se puede respaldar copiando el directorio de datos de la aplicación.

---

## 14. Posibles problemas y soluciones

| Problema | Causa probable | Solución |
|----------|----------------|----------|
| No se conecta a Jellyfin | IP incorrecta, servidor apagado, firewall | Verificar IP, puerto, que Jellyfin esté corriendo, reglas de firewall de Windows |
| Autenticación fallida | Contraseña incorrecta, usuario no existe | Reingresar credenciales, verificar usuario en Jellyfin |
| Video no se reproduce | Códec no compatible, URL de stream inválida | Verificar que Jellyfin pueda transcodificar o servir el archivo directamente |
| App se bloquea al cerrar | Hilo de red pendiente | Asegurar que las peticiones HTTP se cancelen al desmontar componentes |
| Tokens en logs | Error de filtrado | Revisar máscara de secretos en el logger |
| Interfaz lenta en pantallas grandes | Falta de estilos adaptativos | Revisar breakpoints y diseño responsivo |

---

## 15. Criterios de aceptación

- [ ] Se puede configurar IP y puerto del servidor Jellyfin desde la app.
- [ ] Se puede autenticar con un usuario de Jellyfin y obtener el token.
- [ ] Se listan bibliotecas de películas y series.
- [ ] Se muestra ficha básica de película y serie con portada y sinopsis.
- [ ] Se inicia reproducción y se muestran controles (volumen, adelante/atrás, siguiente/anterior, pantalla completa).
- [ ] Se guarda y sincroniza el progreso de reproducción (último capítulo visto).
- [ ] Al perder conexión, la app muestra un estado de error claro y permite reintentar.
- [ ] Los logs se escriben en JSON con UTC y no contienen tokens ni contraseñas.
- [ ] Existe un panel de diagnóstico con estado del servidor y exportación de logs.
- [ ] La aplicación se puede empaquetar e instalar en Windows.

---

## 16. Fases de desarrollo y dependencias entre tareas

| Fase | Tarea | Dependencias | Entregable |
|------|-------|--------------|------------|
| 1 | Configurar proyecto Tauri + React + TypeScript | Rust instalado, Node.js | Esqueleto del proyecto |
| 2 | Implementar sistema de diseño (colores pasteles, tipografía, componentes base) | Fase 1 | Biblioteca de componentes UI |
| 3 | Implementar capa de comandos Rust y cliente HTTP hacia Jellyfin | Fase 1 | Comunicación backend-servidor |
| 4 | Implementar autenticación y almacenamiento seguro de token | Fase 3 | Login funcional |
| 5 | Implementar navegación por bibliotecas y fichas de detalle | Fase 4 | Pantallas de exploración |
| 6 | Implementar reproductor y controles de reproducción | Fase 4 | Reproducción de contenido |
| 7 | Implementar sincronización de progreso (último capítulo, continuar) | Fase 6 | Progreso persistente |
| 8 | Implementar sistema de logs y panel de diagnóstico | Todas las anteriores | Logs y diagnóstico |
| 9 | Empaquetado para Windows (MSI/EXE) y pruebas de instalación | Todas las anteriores | Instalador de la app |

**Dependencia crítica:** La aplicación no puede probarse completamente hasta que el servidor Jellyfin (documento 01) esté accesible en la LAN y se conozca su IP.

---

### Decisiones acordadas para este documento

- **Frontend:** React + TypeScript con Vite.
- **Backend:** Rust + Tauri 2.x.
- **Diseño:** Sistema de diseño propio con paleta pastel (rosa, celeste, crema, blanco, lavanda), definido desde el inicio.
- **Reproductor:** HTML5 `<video>` embebido con controles personalizados en React; delegar transcodificación a Jellyfin.
- **Comunicación:** Todos los comandos pasan por Rust (no llamadas directas fetch desde frontend a Jellyfin) para centralizar logs y tokens.
- **Logs:** JSON estructurado, UTC, ISO 8601, con rotación y retención.

### Cuestiones aún pendientes

- Elección definitiva entre Zustand y React Context para el estado global.
- Definición exacta de los breakpoints de diseño adaptable.
- Confirmar si se incluye actualización automática (`tauri-plugin-updater`) en v1.0 o se deja para v1.1.