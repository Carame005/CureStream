# Plan de Aplicación Móvil — Android Nativo (Kotlin + Jetpack Compose)

**Proyecto:** Ecosistema multimedia local (CureStream)  
**Componente:** Aplicación móvil Android  
**Versión del plan:** 1.0  
**Estado:** Planificación — Fase 3  
**Fecha:** diciembre 2026

---

## 1. Objetivo y alcance

Desarrollar una aplicación Android nativa con Kotlin y Jetpack Compose que permita explorar bibliotecas multimedia, ver fichas de películas y series, reproducir contenido y sincronizar el progreso de reproducción con el servidor Jellyfin dentro de la red local.

La aplicación se compila desde el portátil y se distribuye como APK para instalación en dispositivos Android personales. Al igual que la versión de escritorio, está **desacoplada del servidor**: se conecta a Jellyfin mediante su API REST y puede configurarse para apuntar a cualquier IP de la LAN (incluido el futuro NAS).

### Alcance de la primera versión (v1.0)

| Incluido | No incluido (posterior) |
|----------|-------------------------|
| Explorar bibliotecas de películas y series | Gestión de subtítulos |
| Ver ficha básica de película/serie (título, sinopsis, portada, año, último capítulo visto) | Biblioteca de música |
| Reproducir contenido (streaming) con controles cómodos en móvil (play/pausa, volumen, adelante/atrás, siguiente/anterior, pantalla completa) | Descarga para visualización offline |
| Configuración del servidor (IP, puerto, guardar conexión) | Múltiples perfiles de usuario |
| Autenticación con un único usuario (apiKey de Jellyfin) | Autenticación OAuth / múltiples usuarios |
| Sincronización de progreso (último capítulo visto, continuar reproducción) | Modo offline avanzado con descarga |
| Modo offline limitado (mensaje de desconexión, último estado en caché) | |

---

## 2. Requisitos funcionales

| ID | Requisito | Prioridad |
|----|-----------|-----------|
| MOB-F01 | Permitir configurar la dirección IP y puerto del servidor Jellyfin. | Imprescindible |
| MOB-F02 | Autenticar al usuario contra Jellyfin y obtener un token de sesión (`apiKey`). | Imprescindible |
| MOB-F03 | Listar bibliotecas disponibles y su contenido optimizado para pantallas táctiles. | Imprescindible |
| MOB-F04 | Mostrar ficha básica de película y serie con portada, sinopsis, año y último capítulo visto. | Imprescindible |
| MOB-F05 | Iniciar reproducción de contenido mediante el stream de Jellyfin. | Imprescindible |
| MOB-F06 | Controlar reproducción: reproducir/pausar, volumen, adelante/atrás, siguiente episodio, episodio anterior, pantalla completa. | Imprescindible |
| MOB-F07 | Registrar y sincronizar progreso de reproducción (posición, visto/no visto, último capítulo). | Imprescindible |
| MOB-F08 | Detectar pérdida de conexión con el servidor y mostrar estado de desconexión. | Imprescindible |
| MOB-F09 | Mostrar estados de carga, error y ausencia de resultados. | Imprescindible |
| MOB-F10 | Exportar paquete de diagnóstico con logs de la aplicación. | Imprescindible |
| MOB-F11 | Solicitar y gestionar permisos de red y almacenamiento según Android. | Imprescindible |

---

## 3. Requisitos no funcionales

| ID | Requisito | Criterio |
|----|-----------|----------|
| MOB-NF01 | Desacoplamiento | No depende de que Jellyfin esté en el mismo dispositivo. Se configura la IP del servidor. |
| MOB-NF02 | Identidad visual propia | Interfaz con Jetpack Compose, componentes personalizados, colores pasteles (rosa, celeste, crema, blanco, lavanda), reconocible como parte del mismo ecosistema que la app de escritorio. |
| MOB-NF03 | Navegación móvil cómoda | Barra inferior o cajón lateral, pantallas adaptadas a pantallas táctiles y tamaños pequeños. |
| MOB-NF04 | Adaptación a tamaños de pantalla | Compatible con teléfonos y tablets (diferentes anchos y densidades). |
| MOB-NF05 | Diagnóstico | Logs estructurados en JSON, UTC, niveles TRACE/DEBUG/INFO/WARN/ERROR, IDs de correlación, exportación de diagnóstico. |
| MOB-NF06 | Seguridad | No almacenar contraseñas ni tokens en logs. Almacenamiento seguro del `apiKey` en EncryptedSharedPreferences. |
| MOB-NF07 | Distribución | Generación de APK firmada para instalación en dispositivos personales. |
| MOB-NF08 | Rendimiento | Reproducción fluida, interfaz responsiva sin bloqueos en el hilo principal de UI. |

---

## 4. Arquitectura propuesta

### 4.1 Diagrama de arquitectura (Android)

```mermaid
graph TB
    subgraph App "Aplicación Android"
        subgraph UI "Capa de UI (Jetpack Compose)"
            Screens[Pantallas: Inicio, Biblioteca, Detalle, Reproducción, Configuración, Diagnóstico]
            Components[Componentes personalizados: Tarjetas, Botones, Reproductor, Estados]
            Nav[Navegación - Jetpack Navigation Compose]
            ViewModel[ViewModels por pantalla]
        end

        subgraph Domain "Capa de dominio"
            UseCases[Casos de uso: Autenticar, ObtenerBiblioteca, Reproducir, GuardarProgreso]
            State[Manejadores de estado (Flow / StateFlow)]
        end

        subgraph Data "Capa de datos"
            Repository[Repositorio de Jellyfin]
            ApiService[Cliente Retrofit hacia Jellyfin API]
            SecureStore[Almacenamiento seguro: EncryptedSharedPreferences]
            Database[Base de datos local opcional: Room para caché/progreso]
            Logger[Sistema de logs: Timber + JSON]
        end
    end

    subgraph LAN "Red Local"
        JF[Servidor Jellyfin - API REST puerto 8096]
    end

    Screens --> ViewModel
    ViewModel --> UseCases
    UseCases --> Repository
    Repository --> ApiService
    ApiService -->|HTTP REST| JF
    Repository --> SecureStore
    Repository --> Database
    Logger -->|archivos JSON| SecureStore
    Nav --> Screens
```

### 4.2 Capas y responsabilidades

| Capa | Tecnología | Responsabilidades |
|------|------------|-------------------|
| UI | Jetpack Compose | Pantallas, navegación, componentes personalizados, estados de carga/error, reproductor embebido (ExoPlayer o similar). |
| ViewModel | Android Architecture Components | Estado de pantalla, gestión de ciclos de vida, comunicación con casos de uso. |
| Dominio | Kotlin + Coroutines + Flow | Lógica de negocio pura, casos de uso, flujos de estado reactivos. |
| Datos | Retrofit + OkHttp | Llamadas REST a Jellyfin, serialización JSON, manejo de errores de red. |
| Almacenamiento seguro | EncryptedSharedPreferences | `apiKey`, configuración del servidor, preferencias de usuario. |
| Base de datos local | Room (opcional en v1.0) | Caché de última sesión, progreso de reproducción local antes de sincronizar. |
| Logs | Timber + serializer JSON | Logs estructurados, rotación, niveles, filtrado de secretos. |

---

## 5. Tecnologías y dependencias

| Dependencia | Propósito | Versión aproximada |
|-------------|-----------|-------------------|
| Kotlin | Lenguaje principal | 1.9.x |
| Jetpack Compose | Interfaz de usuario declarativa | 1.6.x |
| Navigation Compose | Navegación entre pantallas | 2.7.x |
| Retrofit | Cliente HTTP REST | 2.9.x |
| OkHttp | Cliente HTTP subyacente, interceptores de logs | 4.12.x |
| Gson / Kotlin Serialization | Serialización JSON | — |
| EncryptedSharedPreferences | Almacenamiento seguro de tokens | Seguridad de AndroidX |
| Room | Base de datos local (opcional v1.0) | 2.6.x |
| ExoPlayer | Reproducción multimedia (si se necesita control nativo) | 2.18.x |
| Timber | Logs de aplicación | 5.0.x |
| Coroutines + Flow | Concurrencia y flujos reactivos | — |
| Hilt | Inyección de dependencias | 2.5.x |

**Reproductor multimedia:** Para v1.0 se evaluará usar ExoPlayer con la URL de stream de Jellyfin, o un WebView con el reproductor web de Jellyfin. La decisión final dependerá de la facilidad de integrar controles personalizados (volumen, adelante/atrás, siguiente/anterior, pantalla completa) y de la compatibilidad de códecs en los dispositivos objetivo.

---

## 6. Organización de paquetes y módulos

```
com.curestream.mobile/
├── ui/
│   ├── theme/           # Colores, tipografía, sistema de diseño Compose
│   ├── components/      # Componentes reutilizables (tarjetas, botones, estados)
│   │   ├── media/       # Tarjetas de película/serie, botones de reproducción
│   │   └── states/      # Pantallas de carga, error, vacío, desconexión
│   ├── screens/         # Pantallas principales
│   │   ├── LoginScreen.kt
│   │   ├── ServerConfigScreen.kt
│   │   ├── LibraryScreen.kt
│   │   ├── DetailScreen.kt
│   │   ├── PlayerScreen.kt
│   │   └── DiagnosticScreen.kt
│   └── nav/             # Gráfico de navegación (NavHost)
├── domain/
│   ├── model/           # Modelos de dominio (Movie, Serie, Episode, User, Session)
│   ├── repository/      # Interfaces de repositorio
│   └── usecase/         # Casos de uso (Authenticate, GetLibrary, PlayContent, SaveProgress)
├── data/
│   ├── repository/      # Implementaciones de repositorio
│   ├── api/             # Retrofit services, OkHttp interceptors, DTOs de Jellyfin
│   ├── local/           # Room DAO, entidades, base de datos
│   └── secure/          # EncryptedSharedPreferences wrapper
├── di/                  # Módulos de Hilt (AppModule, NetworkModule, DatabaseModule)
├── util/                # Utilidades (formateo de fechas, máscara de secretos, validadores)
└── log/                 # Configuración de logs estructurados (JSON, rotación)
```

---

## 7. Flujos de funcionamiento

### 7.1 Flujo de autenticación y configuración inicial

```mermaid
sequenceDiagram
    participant U as Usuario
    participant UI as Pantalla de configuración/login (Compose)
    participant VM as ServerViewModel / AuthViewModel
    participant REPO as JellyfinRepository
    participant API as Retrofit ApiService
    participant JF as Jellyfin API

    U->>UI: Ingresa IP y puerto del servidor
    UI->>VM: saveServerConfig(ip, port)
    VM->>REPO: testConnection(ip, port)
    REPO->>API: GET /System/Info
    API->>JF: Petición HTTP
    JF-->>API: Respuesta del servidor
    API-->>REPO: Resultado
    REPO-->>VM: Conexión OK / ERROR
    VM-->>UI: Mostrar resultado

    U->>UI: Ingresa usuario y contraseña
    UI->>VM: authenticate(username, password)
    VM->>REPO: authenticate(username, password)
    REPO->>API: POST /Users/AuthenticateByName
    API->>JF: Petición de autenticación
    JF-->>API: Token (apiKey)
    API-->>REPO: Token
    REPO->>REPO: Guardar en EncryptedSharedPreferences (sin logs)
    REPO-->>VM: Autenticado
    VM-->>UI: Navegar a biblioteca principal
```

### 7.2 Flujo de reproducción y progreso

```mermaid
sequenceDiagram
    participant U as Usuario
    participant UI as Pantalla de detalle / reproductor (Compose)
    participant VM as PlayerViewModel
    participant REPO as JellyfinRepository
    participant API as Retrofit ApiService
    participant JF as Jellyfin API

    U->>UI: Selecciona película o episodio
    UI->>VM: requestPlayback(itemId)
    VM->>REPO: getPlaybackInfo(itemId)
    REPO->>API: GET /Items/{id}/PlaybackInfo
    API->>JF: Petición con apiKey
    JF-->>API: URL de stream
    API-->>REPO: URL de stream
    REPO-->>VM: URL de reproducción
    VM-->>UI: Iniciar reproductor con controles
    U->>UI: Pausa / cierra aplicación
    UI->>VM: saveProgress(itemId, position, played)
    VM->>REPO: saveProgress(...)
    REPO->>API: POST /Sessions/{id}/Progress
    API->>JF: Guardar progreso
    JF-->>API: OK
    API-->>REPO: Confirmado
    REPO-->>VM: Progreso guardado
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

**Regla de desacoplamiento:** Toda la lógica de comunicación reside en la capa de datos (Repository + ApiService). La UI y el dominio no conocen los detalles de HTTP ni de los endpoints de Jellyfin.

---

## 9. Gestión de errores y logs (prioridad máxima)

### 9.1 Formato de logs estructurado

Todos los logs de la aplicación Android seguirán este esquema:

```json
{
  "timestamp": "2026-12-27T10:15:30.123Z",
  "level": "INFO",
  "component": "mobile.android",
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

| Nivel | Uso en la aplicación móvil |
|-------|----------------------------|
| TRACE | Entrada/salida de casos de uso, peticiones de red internas |
| DEBUG | Parámetros de peticiones (sin secretos), cambios de estado de UI |
| INFO | Inicio de app, autenticación exitosa, biblioteca cargada, progreso guardado |
| WARN | Servidor lento, intento de reconexión, caché utilizado por desconexión |
| ERROR | Fallo de autenticación, error de red, fallo de reproducción, excepción no controlada |

### 9.3 Campos obligatorios

`timestamp`, `level`, `component`, `version`, `sessionId`, `operationId`, `correlationId`, `message`, `details`, `durationMs`, `result`, `error` (opcional, solo si hay fallo).

### 9.4 Filtrado de secretos

- Nunca registrar `apiKey`, contraseñas, tokens de sesión completos.
- Si se necesita registrar un token para diagnóstico, mostrar solo los últimos 4 caracteres precedidos de asteriscos (`****1234`).
- No registrar rutas de archivos personales ni nombres de contenido privado a menos que sea estrictamente necesario para reproducir un error.

### 9.5 Almacenamiento y rotación

- Los logs se escriben en el almacenamiento interno de la aplicación (directorio de archivos de la app, accesible solo por ella).
- Rotación por tamaño (máximo 20 MB por archivo) y por día.
- Retención configurable (por defecto 30 días).
- Los logs antiguos se eliminan tras el período de retención.

### 9.6 Exportación de diagnóstico

Desde la pantalla de diagnóstico de la app, el usuario podrá exportar un ZIP o archivo de texto que contenga:
- Logs de los últimos 7 días.
- Configuración no sensible (IP del servidor, puerto, versión de la app).
- Resultado del último health check al servidor.
- Información de versión de Android, Kotlin y Compose.

### 9.7 Pantalla de diagnóstico dentro de la app

Pantalla dedicada que muestra:
- Estado de conexión con Jellyfin (conectado / desconectado / error).
- Última hora de sincronización exitosa.
- Últimos errores registrados (sin secretos).
- Botón para reintentar conexión.
- Botón para exportar paquete de diagnóstico y compartirlo (por ejemplo, por correo o copiar a carpeta).

### 9.8 Ejemplo de registro de error

```json
{
  "timestamp": "2026-12-27T10:18:02.451Z",
  "level": "ERROR",
  "component": "mobile.android.api",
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
    "exception": "IOException",
    "stack": "..."
  }
}
```

---

## 10. Seguridad

### 10.1 Almacenamiento de credenciales

- El `apiKey` de Jellyfin se almacena en `EncryptedSharedPreferences` (Android Security Library).
- Nunca se guarda la contraseña del usuario en disco; solo el token obtenido tras autenticarse.
- Los tokens no se escriben en logs.

### 10.2 Comunicación

- En v1.0: solo HTTP dentro de la LAN. No se requiere HTTPS.
- Las peticiones incluyen el `apiKey` en encabezado o parámetro de consulta, según la API de Jellyfin.

### 10.3 Permisos de Android

- `INTERNET`: para comunicarse con Jellyfin.
- Si se usa almacenamiento externo para caché o exportación de logs: `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` (según versión de Android).

### 10.4 Validación de entradas

- Validar formato de IP y rango de puerto antes de intentar conexión.
- Validar respuestas del servidor antes de usarlas en la UI.

---

## 11. Estrategia de pruebas

| Tipo | Descripción | Alcance |
|------|-------------|---------|
| Unitarias | ViewModels, casos de uso, funciones puras de formateo y máscara de secretos. | Dominio y UI |
| Unitarias | Repositorio con API mockeada (MockWebServer). | Datos |
| Integración | Flujo completo: autenticación → biblioteca → reproducción → progreso (contra servidor real o mockeado). | App completa |
| Interfaz (UI) | Pruebas de Compose (Compose Test Rule): navegación, estados de carga, pantallas de error. | UI |
| Instrumentadas | Pruebas en emulador o dispositivo físico: instalación del APK, conectividad LAN, reproducción. | Dispositivo real |

**Herramientas sugeridas:** JUnit 5, MockK, MockWebServer, Compose Test Rule, Espresso (opcional), Android Studio.

---

## 12. Compilación y distribución mediante APK

### 12.1 Generación del APK

1. Configurar `build.gradle` con `minSdkVersion` y `targetSdkVersion` adecuados (por ejemplo, mínimo Android 7.0 / API 24, objetivo Android 14 / API 34).
2. Crear un keystore de firma (`keytool`) para firmar el APK.
3. Generar APK de release: `./gradlew assembleRelease`.
4. El APK firmado se encuentra en `app/build/outputs/apk/release/`.

### 12.2 Instalación en dispositivos

- Transferir el APK al dispositivo Android (USB, correo, conexión local).
- Habilitar "Instalar aplicaciones desconocidas" si se instala fuera de Google Play.
- Instalar el APK y ejecutar la aplicación.
- Al primera ejecución, configurar IP y puerto del servidor Jellyfin.

### 12.3 Actualizaciones

- En v1.0: las actualizaciones se instalan manualmente generando un nuevo APK y transferiéndolo al dispositivo.
- Posteriormente se puede evaluar actualización automática desde un servidor privado o GitHub Releases.

---

## 13. Mantenimiento y actualizaciones

### 13.1 Actualizaciones de la aplicación

- Cada versión lleva un número semántico (ej. `1.0.0`) registrado en `build.gradle` y en los logs.
- El código fuente se mantiene en el portátil de desarrollo; los APK se generan y se transfieren manualmente al dispositivo.

### 13.2 Cambio de servidor (migración al NAS)

- Si la IP del servidor Jellyfin cambia, el usuario puede actualizarla desde la pantalla de configuración de la app sin recompilar.

### 13.3 Copias de seguridad

- La configuración local (IP, token) se respalda con el respaldo del dispositivo o se configura de nuevo manualmente.

---

## 14. Posibles problemas y soluciones

| Problema | Causa probable | Solución |
|----------|----------------|----------|
| No se conecta a Jellyfin | IP incorrecta, servidor apagado, dispositivo en otra red Wi-Fi | Verificar IP, puerto, misma LAN, firewall del PC |
| Autenticación fallida | Contraseña incorrecta, usuario no existe | Reingresar credenciales |
| Video no se reproduce | Códec no compatible, ExoPlayer no soporta el formato | Probar con reproductor web de Jellyfin o transcodificación en el servidor |
| App se cierra al fondo | Proceso muerto por sistema Android | Usar ViewModel + WorkManager si es necesario para progreso |
| Tokens en logs | Error de filtrado | Revisar máscara de secretos en el interceptor de logs |
| Interfaz distorsionada en tablets | Falta de diseños adaptativos | Usar `windowSizeClass` de Compose y layouts responsivos |

---

## 15. Criterios de aceptación

- [ ] Se puede configurar IP y puerto del servidor Jellyfin desde la app.
- [ ] Se puede autenticar con un usuario de Jellyfin y obtener el token de forma segura.
- [ ] Se listan bibliotecas de películas y series optimizado para móvil.
- [ ] Se muestra ficha básica de película y serie con portada y sinopsis.
- [ ] Se inicia reproducción y se muestran controles (volumen, adelante/atrás, siguiente/anterior, pantalla completa).
- [ ] Se guarda y sincroniza el progreso de reproducción (último capítulo visto).
- [ ] Al perder conexión, la app muestra un estado de error claro y permite reintentar.
- [ ] Los logs se escriben en JSON con UTC y no contienen tokens ni contraseñas.
- [ ] Existe una pantalla de diagnóstico con estado del servidor y exportación de logs.
- [ ] Se genera un APK firmado instalable en dispositivos Android.

---

## 16. Fases de desarrollo y dependencias entre tareas

| Fase | Tarea | Dependencias | Entregable |
|------|-------|--------------|------------|
| 1 | Configurar proyecto Android con Kotlin, Compose, Hilt y Retrofit | Android Studio, JDK 17 | Esqueleto del proyecto |
| 2 | Implementar sistema de diseño Compose (colores pasteles, tipografía, componentes base) | Fase 1 | Biblioteca de componentes UI |
| 3 | Implementar capa de datos: Retrofit, ApiService, Repository, EncryptedSharedPreferences | Fase 1 | Comunicación con Jellyfin |
| 4 | Implementar autenticación y almacenamiento seguro de token | Fase 3 | Login funcional |
| 5 | Implementar navegación, pantallas de biblioteca y detalle | Fase 4 | Exploración de contenidos |
| 6 | Implementar reproductor y controles de reproducción | Fase 4 | Reproducción de contenido |
| 7 | Implementar sincronización de progreso (último capítulo, continuar) | Fase 6 | Progreso persistente |
| 8 | Implementar sistema de logs y pantalla de diagnóstico | Todas las anteriores | Logs y diagnóstico |
| 9 | Generar APK firmado y probar instalación en dispositivo | Todas las anteriores | APK distribuible |

**Dependencia crítica:** La aplicación no puede probarse completamente contra un servidor real hasta que Jellyfin (documento 01) esté accesible en la LAN y se conozca su IP.

---

### Decisiones acordadas para este documento

- **Lenguaje:** Kotlin.
- **UI:** Jetpack Compose con sistema de diseño propio (paleta pastel: rosa, celeste, crema, blanco, lavanda).
- **Arquitectura:** Capas limpias (UI → Domain → Data) con ViewModel, UseCases, Repository, Retrofit.
- **Almacenamiento seguro:** EncryptedSharedPreferences para el `apiKey`.
- **Reproductor:** Por definir entre ExoPlayer nativo o WebView con reproductor de Jellyfin (se decidirá en desarrollo según facilidad de controles personalizados).
- **Comunicación:** Toda la lógica de red en la capa de datos; desacoplada de UI.
- **Logs:** JSON estructurado, UTC, ISO 8601, con rotación y retención.

### Cuestiones aún pendientes

- Elección definitiva del reproductor multimedia (ExoPlayer vs WebView).
- Definición de breakpoints para adaptación a tablets.
- Confirmar si se incluye base de datos local Room en v1.0 o solo caché en memoria.