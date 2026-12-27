# Plan de Infraestructura — Jellyfin

**Proyecto:** Ecosistema multimedia local (CureStream)  
**Componente:** Infraestructura multimedia (servidor Jellyfin)  
**Versión del plan:** 1.0  
**Estado:** Planificación — Fase 3  
**Fecha:** diciembre 2026

---

## 1. Objetivo y alcance

Proveer un servidor multimedia central basado en **Jellyfin** que gestione bibliotecas de películas y series, metadatos, usuarios, autenticación y reproducción mediante streaming dentro de una red local (LAN).

El servidor debe ser **independiente de las aplicaciones cliente**. Las aplicaciones de escritorio (Tauri + React) y móvil (Kotlin + Jetpack Compose) se comunican con Jellyfin exclusivamente a través de su **API REST documentada** y sus mecanismos oficiales de reproducción.

El servidor se desplegará inicialmente en un PC con Windows. La arquitectura debe permitir migrar la infraestructura a un NAS futuro sin rediseñar ni modificar las aplicaciones cliente.

### Alcance de esta primera versión (v1.0)

| Incluido | No incluido (posterior) |
|----------|-------------------------|
| Biblioteca de películas | Biblioteca de música |
| Biblioteca de series, temporadas y episodios | Descarga para visualización offline |
| Descarga automática de metadatos y portadas | Acceso remoto desde Internet (WAN) |
| Gestión de subtítulos básicos (archivos externos) | Transcodificación avanzada por hardware (opcional) |
| Un usuario inicial (autenticación nativa de Jellyfin) | Múltiples perfiles de usuario |
| Soporte para más usuarios en el futuro | Integración con proveedores externos de identidad (OAuth) |

---

## 2. Requisitos funcionales

| ID | Requisito | Prioridad |
|----|-----------|-----------|
| INF-F01 | Exponer API REST autenticada para clientes locales (bibliotecas, ítems, reproducción, sesiones, progreso). | Imprescindible |
| INF-F02 | Soportar al menos una biblioteca de películas y una de series con temporadas/episodios. | Imprescindible |
| INF-F03 | Descargar y gestionar metadatos (sinopsis, género, año, director, reparto, portada, fanart). | Imprescindible |
| INF-F04 | Gestionar archivos de subtítulos externos asociados a películas y episodios. | Imprescindible |
| INF-F05 | Permitir streaming de contenido a clientes dentro de la misma LAN. | Imprescindible |
| INF-F06 | Soportar al menos un usuario con autenticación nativa (usuario/contraseña en Jellyfin). | Imprescindible |
| INF-F07 | Registrar el progreso de reproducción (posición, estado visto/no visto, último capítulo visto). | Imprescindible |
| INF-F08 | Exponer estado de salud del servidor (health check) para diagnóstico de clientes. | Imprescindible |
| INF-F09 | Permitir configurar rutas de almacenamiento de bibliotecas y configuración mediante variables de entorno o volúmenes. | Imprescindible (portabilidad NAS) |
| INF-F10 | Rotar y conservar logs del servidor según política configurable. | Imprescindible |

---

## 3. Requisitos no funcionales

| ID | Requisito | Criterio |
|----|-----------|----------|
| INF-NF01 | Desacoplamiento cliente-servidor | Las apps no dependen de que Jellyfin esté en el mismo dispositivo. |
| INF-NF02 | Portabilidad | Migración al NAS cambiando solo rutas/volúmenes, sin modificar código de clientes. |
| INF-NF03 | Fiabilidad | El servidor debe reiniciarse automáticamente tras fallo (política de Docker). |
| INF-NF04 | Diagnóstico | Logs estructurados en JSON, UTC, niveles TRACE/DEBUG/INFO/WARN/ERROR. |
| INF-NF05 | Seguridad | No almacenar secretos en logs; red local únicamente; sin exposición a Internet en v1. |
| INF-NF06 | Mantenibilidad | Configuración centralizada en `docker-compose.yml` y archivos de configuración externos. |
| INF-NF07 | Observabilidad | Endpoint de salud (`/health`) y logs accesibles para diagnóstico. |

---

## 4. Arquitectura propuesta

### 4.1 Diagrama general

```mermaid
graph TB
    subgraph LAN "Red Local (LAN)"
        PC_Server[PC - Servidor Jellyfin]
        Laptop[Portátil - Desarrollo]
        Movil[Dispositivo Android]
    end

    subgraph Jellyfin "Contenedor Jellyfin (Docker Compose)"
        API[API REST Jellyfin - Puerto 8096]
        Web[Interfaz Web Jellyfin]
        Media[Motor de reproducción/transcodificación]
        Metadata[Gestor de metadatos]
        Auth[Autenticación nativa]
    end

    subgraph Almacenamiento "Volúmenes y carpetas del host"
        Config[/config - configuración Jellyfin]
        Data[/data - datos, metadatos, caché]
        MediaFiles[/media - archivos multimedia]
        Logs[/logs - logs del servidor]
    end

    PC_Server -->|Docker Compose| Jellyfin
    Jellyfin -->|volúmenes mapeados| Almacenamiento
    Laptop -.->|HTTP 8096 LAN| API
    Movil -.->|HTTP 8096 LAN| API
    API --> Metadata
    API --> Media
    API --> Auth
```

### 4.2 Responsabilidades del servidor

| Responsabilidad | Detalle |
|-----------------|---------|
| Gestión de bibliotecas | Escaneo de carpetas, identificación de contenido, organización por películas/series/temporadas/episodios. |
| Metadatos | Descarga de portadas, sinopsis, información de reparto mediante proveedores configurados (TheMovieDB, TheTVDB, etc.). |
| Autenticación | Validación de usuarios nativos de Jellyfin, emisión de tokens de sesión para API. |
| Streaming | Entrega de archivos multimedia a clientes mediante HTTP range requests; transcodificación si es necesario. |
| Progreso de reproducción | Almacenamiento de posición de reproducción, estado visto/no visto, último capítulo visto por usuario. |
| Logs y diagnóstico | Escritura de logs estructurados, rotación, endpoint de salud. |

### 4.3 ¿Por qué Docker Compose frente a instalación nativa?

| Criterio | Docker Compose (recomendado) | Instalación nativa Windows |
|----------|------------------------------|----------------------------|
| Portabilidad al NAS | Muy alta: mismo `docker-compose.yml`, solo cambiar rutas de volúmenes. | Media: requiere reinstalación y reconfiguración en el NAS. |
| Aislamiento | Alto: dependencias de Jellyfin no afectan al sistema host. | Bajo: se instala directamente en Windows. |
| Actualizaciones | Sencillas: `docker-compose pull` + `up -d`. | Mediante instalador de Jellyfin para Windows. |
| Limpieza | Fácil de eliminar sin dejar residuos en el registro de Windows. | Puede dejar claves de registro y carpetas. |
| Complejidad inicial | Requiere Docker Desktop instalado. | Ejecutable directo, más sencillo de iniciar. |

**Decisión:** Docker Compose. Justificación: prioridad de portabilidad hacia el NAS y aislamiento del entorno de desarrollo.

---

## 5. Tecnologías y dependencias

| Componente | Tecnología | Versión aproximada | Notas |
|------------|------------|-------------------|-------|
| Servidor multimedia | Jellyfin | 10.8.x | Última estable en momento del plan. |
| Contenedorización | Docker Engine | 28.x | Ya disponible en el entorno. |
| Orquestación | Docker Compose | v2.40.x | Ya disponible en el entorno. |
| Sistema operativo host | Windows 10/11 | — | PC inicial y futuro NAS (posiblemente Linux-based NAS). |
| API de comunicación | REST sobre HTTP | — | Puerto 8096 por defecto. |
| Formato de logs | JSON | — | Estructurado, UTC ISO 8601. |

---

## 6. Estructura de directorios y volúmenes

En el host (PC), la carpeta raíz del despliegue será algo como:

```
C:\CureStream\jellyfin\
├── docker-compose.yml
├── .env
├── config/            --> mapeado a /config en el contenedor
├── data/              --> mapeado a /data en el contenedor
├── media/             --> mapeado a /media en el contenedor (bibliotecas)
│   ├── peliculas/
│   └── series/
└── logs/              --> mapeado a /logs en el contenedor
```

### Ejemplo de `docker-compose.yml`

```yaml
version: "3.8"

services:
  jellyfin:
    image: jellyfin/jellyfin:10.8
    container_name: jellyfin
    restart: unless-stopped
    ports:
      - "8096:8096"
    environment:
      - TZ=Europe/Madrid
      - JELLYFIN_PUBLISHED_SERVER_URL=http://${JELLYFIN_HOST_IP}:8096
    volumes:
      - ./config:/config
      - ./data:/data
      - ./media:/media
      - ./logs:/logs
    network_mode: host  # o bridge con puertos mapeados, según preferencia
```

> **Nota:** El archivo `.env` contendrá variables como `JELLYFIN_HOST_IP` (IP del PC en la LAN) para evitar rutas hardcodeadas.

---

## 7. Flujos de funcionamiento

### 7.1 Inicio del servidor

```mermaid
sequenceDiagram
    participant HOST as Host Windows
    participant DC as Docker Compose
    participant JF as Jellyfin Container
    HOST->>DC: docker-compose up -d
    DC->>JF: Descargar imagen si no existe
    DC->>JF: Iniciar contenedor con volúmenes mapeados
    JF->>JF: Cargar configuración desde /config
    JF->>JF: Escanear bibliotecas en /media
    JF->>HOST: Exponer API en puerto 8096
    JF->>JF: Escribir log JSON (nivel INFO): servidor iniciado
```

### 7.2 Consumo de contenido desde cliente

```mermaid
sequenceDiagram
    participant APP as App Cliente (Tauri / Android)
    participant LAN as Red Local
    participant JF as Jellyfin API
    APP->>LAN: HTTP GET /Items?userId=... (búsqueda)
    LAN->>JF: Petición autenticada (apiKey o token)
    JF->>JF: Validar sesión y permisos
    JF->>APP: JSON con lista de ítems
    APP->>JF: HTTP POST /Sessions/Playing (iniciar reproducción)
    JF->>APP: URL de stream del contenido
    APP->>JF: HTTP range requests (descarga progresiva del media)
    JF->>APP: Flujo de bytes del archivo multimedia
    APP->>JF: POST /Sessions/{id}/Progress (actualizar progreso)
    JF->>JF: Guardar progreso en base de datos
```

---

## 8. Comunicación con los demás componentes

Todas las comunicaciones cliente-servidor se realizan mediante la **API REST de Jellyfin** sobre HTTP en el puerto `8096` dentro de la LAN.

### Contratos de comunicación principales

| Endpoint | Uso | Autenticación |
|----------|-----|---------------|
| `GET /System/Info` | Información del servidor y versión | No requerida (o opcional) |
| `GET /health` | Health check para diagnóstico | No requerida |
| `POST /Users/AuthenticateByName` | Autenticación de usuario | Credenciales en cuerpo |
| `GET /Users/{id}/Items` | Navegación por bibliotecas | `apiKey` o `MediaBrowser-Token` |
| `GET /Items/{id}` | Ficha detallada de película/serie | `apiKey` |
| `GET /Items/{id}/PlaybackInfo` | Información para iniciar reproducción | `apiKey` |
| `GET /Items/{id}/Video/stream` | Stream del archivo multimedia | `apiKey` |
| `POST /Sessions/{id}/Progress` | Actualizar progreso de reproducción | `apiKey` |
| `GET /Users/{id}/Views/Latest` | Último contenido visto | `apiKey` |

**Regla de desacoplamiento:** Las aplicaciones cliente nunca acceden directamente al sistema de archivos del servidor ni a la base de datos de Jellyfin. Toda interacción pasa por la API REST.

---

## 9. Gestión de errores y logs

Este apartado tiene **prioridad máxima** en el proyecto.

### 9.1 Formato de logs

Todos los logs del servidor Jellyfin (y de los contenedores asociados) seguirán este formato estructurado:

```json
{
  "timestamp": "2026-12-27T10:15:30.123Z",
  "level": "INFO",
  "component": "jellyfin.server",
  "version": "10.8.x",
  "host": "192.168.1.50",
  "sessionId": "sess_abc123",
  "operationId": "op_play_001",
  "correlationId": "corr_xyz789",
  "message": "Servidor Jellyfin iniciado correctamente",
  "details": {
    "port": 8096,
    "libraries": ["peliculas", "series"],
    "users": 1
  },
  "durationMs": 450,
  "result": "success"
}
```

### 9.2 Niveles de severidad

| Nivel | Uso | Ejemplo |
|-------|-----|---------|
| TRACE | Traza de flujo muy detallada | Entrada/salida de métodos internos |
| DEBUG | Información de depuración | Parámetros de una petición API |
| INFO | Eventos normales del sistema | Inicio del servidor, biblioteca escaneada |
| WARN | Situaciones anómitas sin fallo | Transcodificación lenta, cliente desconectado temporalmente |
| ERROR | Fallos que impiden operación normal | Fallo de autenticación, archivo no encontrado, error de red |

### 9.3 Campos obligatorios en cada registro

1. `timestamp` — UTC, formato ISO 8601 (`YYYY-MM-DDThh:mm:ss.sssZ`).
2. `level` — TRACE, DEBUG, INFO, WARN, ERROR.
3. `component` — identificador del componente generador (por ejemplo, `jellyfin.server`, `jellyfin.api`, `jellyfin.playback`).
4. `version` — versión del servicio (por ejemplo, `10.8.0`).
5. `sessionId` — identificador de sesión de usuario o de servicio.
6. `operationId` — identificador de la operación concreta (por ejemplo, `op_login`, `op_stream_movie`).
7. `correlationId` — identificador para rastrear una operación a través de varios componentes (cliente → servidor → almacenamiento).
8. `message` — descripción legible del evento.
9. `details` — objeto con contexto técnico relevante (códigos HTTP, rutas, IDs de ítem, etc.).
10. `durationMs` — duración de la operación cuando corresponda.
11. `result` — `success`, `failure`, `partial`, `warning`.
12. `error` — solo si `result` es `failure`: código, excepción, stack trace (sin secretos).

### 9.4 Filtrado de datos sensibles

**Nunca se registrarán:**
- Contraseñas de usuarios.
- Tokens de sesión (`apiKey`, `MediaBrowser-Token`, JWT).
- Claves API de proveedores de metadatos.
- Cadenas de conexión con credenciales embebidas.
- Contenidos personales o rutas que revelen nombres de archivos privados del usuario (salvo en logs de depuración locales con consentimiento explícito).

Si un campo sensible debe incluirse para diagnóstico, se enmascarará (por ejemplo, `tk****1234`) o se omitirá.

### 9.5 Rotación y conservación

- **Rotación:** por tamaño (máximo 100 MB por archivo) y por tiempo (nuevo archivo cada día).
- **Conservación:** 30 días por defecto, configurable mediante variable de entorno `JELLYFIN_LOG_RETENTION_DAYS`.
- Los logs rotados se comprimen (gzip) y se eliminan tras el período de retención.

### 9.6 Exportación de paquete de diagnóstico

El servidor debe permitir generar un archivo ZIP que contenga:
- Logs de los últimos 7 días (o rango configurable).
- Copia del `docker-compose.yml` y `.env` (sin secretos).
- Estado de contenedores (`docker ps`, `docker inspect`).
- Resultado de health check (`/System/Info`, `/health`).
- Información de red local (IP, puertos abiertos).

Este paquete se genera desde la interfaz web de Jellyfin o mediante script, y se puede entregar al soporte o revisar localmente.

### 9.7 Procedimiento de diagnóstico por tipo de problema

| Problema | Logs a consultar | Qué buscar |
|----------|------------------|------------|
| No se puede conectar desde cliente | `jellyfin.server`, logs de Docker, logs de red | Errores de enlace al puerto 8096, reglas de firewall, IP incorrecta |
| Autenticación fallida | `jellyfin.auth`, `jellyfin.api` | Código HTTP 401, usuario no encontrado, contraseña incorrecta |
| Película no se reproduce | `jellyfin.playback`, `jellyfin.api` | Errores HTTP 404/500 en stream, códec no compatible, permiso de archivo |
| Metadatos no se descargan | `jellyfin.metadata` | Errores de conexión a proveedores externos (TMDb, TVDb) |
| Progreso no se guarda | `jellyfin.api`, `jellyfin.database` | Errores de escritura en base de datos, userId inválido |
| Servidor no responde | Logs de contenedor Docker, `docker events` | Contenedor caído, OOM kill, puerto en uso |

---

## 10. Seguridad

### 10.1 Red y acceso

- **Solo LAN:** En v1 no hay acceso remoto desde Internet. No se abre el puerto 8096 en el router.
- **Firewall de Windows:** Permitir tráfico entrante solo en el puerto 8096 desde la subred local (por ejemplo, `192.168.1.0/24`).
- **Descubrimiento:** Jellyfin anuncia su presencia en la LAN mediante mDNS/UPnP opcional; las clientes pueden configurarse con la IP estática del PC.

### 10.2 Autenticación

- Usuarios nativos de Jellyfin (usuario + contraseña hashada).
- En v1.0: un solo usuario. Estructura preparada para añadir más usuarios sin cambiar el servidor.
- Las aplicaciones cliente almacenan el `apiKey` o token de sesión de forma segura (no en texto plano en logs).

### 10.3 Almacenamiento

- Los archivos multimedia residen en carpetas fuera del contenedor, mapeadas como volúmenes.
- Los permisos de lectura deben permitir al contenedor Jellyfin acceder a los archivos de medios.

### 10.4 Secretos

- Las contraseñas y API keys se gestionan mediante variables de entorno (`.env`) y nunca se escriben en código fuente ni en logs.

---

## 11. Estrategia de pruebas

| Tipo | Descripción | Herramienta |
|------|-------------|-------------|
| Prueba de humo | Iniciar contenedor, acceder a `http://<ip>:8096`, verificar interfaz web. | Navegador web |
| Prueba de API | Llamar a `/System/Info` y `/health` desde cliente. | cURL, Postman o cliente de la app |
| Prueba de biblioteca | Añadir carpeta de películas/series, verificar escaneo y metadatos. | Interfaz web de Jellyfin |
| Prueba de reproducción | Iniciar stream desde cliente, verificar flujo de datos y progreso. | App cliente + reproductor |
| Prueba de red | Verificar conectividad desde portátil y móvil en la misma LAN. | `ping`, `telnet <ip> 8096` |
| Prueba de migración | Copiar volúmenes a otra máquina, levantar `docker-compose.yml`, verificar acceso. | Segundo PC o máquina virtual |

---

## 12. Instalación y configuración

### 12.1 Requisitos previos en el PC

1. Instalar Docker Desktop para Windows (incluye Docker Engine y Docker Compose).
2. Crear la carpeta raíz del despliegue: `C:\CureStream\jellyfin\`.
3. Crear las subcarpetas: `config/`, `data/`, `media/`, `logs/`.
4. Colocar los archivos multimedia en `./media/peliculas/` y `./media/series/` siguiendo la estructura esperada por Jellyfin.
5. Crear el archivo `.env` con la IP del PC en la LAN.
6. Crear el archivo `docker-compose.yml`.
7. Ejecutar `docker-compose up -d`.

### 12.2 Configuración inicial de Jellyfin (interfaz web)

1. Acceder a `http://<ip-del-pc>:8096` desde el navegador.
2. Asistente de configuración: idioma, biblioteca de películas, biblioteca de series, rutas de carpetas.
3. Crear el primer usuario (autenticación nativa).
4. Configurar proveedores de metadatos (TheMovieDB, TheTVDB).
5. Anotar la IP y el puerto para configurar las aplicaciones cliente.

### 12.3 Variables de entorno clave

| Variable | Descripción | Valor ejemplo |
|----------|-------------|---------------|
| `JELLYFIN_HOST_IP` | IP del servidor en la LAN | `192.168.1.50` |
| `TZ` | Zona horaria | `Europe/Madrid` |
| `JELLYFIN_LOG_RETENTION_DAYS` | Días de retención de logs | `30` |

---

## 13. Mantenimiento y actualizaciones

| Tarea | Frecuencia | Procedimiento |
|-------|------------|---------------|
| Actualizar imagen de Jellyfin | Mensual o cuando haya nueva versión | `docker-compose pull` + `docker-compose up -d` |
| Revisar rotación de logs | Automática (Docker/logrotate) | Verificar que no crezcan sin límite |
| Copia de seguridad de configuración | Semanal | Copiar carpeta `config/` y `data/` a unidad externa |
| Copia de seguridad de metadatos | Semanal | Incluida en `data/` |
| Comprobar salud del servidor | Diaria (automatizable) | Consultar `http://<ip>:8096/health` |

### Migración al NAS (futuro)

1. Instalar Docker en el NAS.
2. Copiar las carpetas `config/`, `data/`, `media/` y `logs/` al NAS.
3. Copiar `docker-compose.yml` y `.env` (ajustar IP si cambia).
4. Ejecutar `docker-compose up -d`.
5. Las aplicaciones cliente solo necesitan actualizar la IP del servidor si cambia.

---

## 14. Posibles problemas y soluciones

| Problema | Causa probable | Solución |
|----------|----------------|----------|
| El contenedor no inicia | Puerto 8096 ya en uso | Cambiar puerto en `docker-compose.yml` o liberar el puerto |
| Cliente no encuentra el servidor | IP incorrecta o firewall bloquea | Verificar IP del PC, reglas de firewall de Windows, misma LAN |
| No se descargan metadatos | Sin conexión a Internet o proveedor caído | Verificar conexión, cambiar proveedor en Jellyfin |
| Video no se reproduce | Códec no compatible o permiso de archivo | Habilitar transcodificación en Jellyfin, verificar permisos de carpeta |
| Progreso no se sincroniza | userId incorrecto o sesión expirada | Reautenticar, verificar ID de usuario en peticiones |
| Disco lleno | Logs o metadatos crecen sin control | Configurar rotación y retención de logs |

---

## 15. Criterios de aceptación

- [ ] Se puede iniciar Jellyfin mediante `docker-compose up -d`.
- [ ] La interfaz web es accesible desde el navegador en `http://<ip-pc>:8096`.
- [ ] Se puede crear al menos un usuario y autenticarse.
- [ ] Se puede añadir una biblioteca de películas y una de series y se escanean correctamente.
- [ ] Se descargan metadatos y portadas para al menos un ítem.
- [ ] Una aplicación cliente puede listar ítems mediante la API REST.
- [ ] Una aplicación cliente puede iniciar reproducción de un archivo multimedia.
- [ ] Los logs se escriben en formato JSON con marcas de tiempo UTC.
- [ ] Los secretos (contraseñas, tokens) no aparecen en los logs.
- [ ] La carpeta de medios puede moverse y el servidor seguir funcionando ajustando el volumen.

---

## 16. Fases de desarrollo y dependencias entre tareas

| Fase | Tarea | Dependencias | Entregable |
|------|-------|--------------|------------|
| 1 | Instalar Docker Desktop en el PC | — | Docker operativo |
| 2 | Crear estructura de carpetas y `docker-compose.yml` | Fase 1 | Archivos de despliegue |
| 3 | Levantar Jellyfin y crear usuario inicial | Fase 2 | Servidor accesible en LAN |
| 4 | Configurar bibliotecas y escaneo de medios | Fase 3 | Bibliotecas operativas |
| 5 | Configurar firewall y red local | Fase 3 | Acceso desde otros dispositivos |
| 6 | Validar logs JSON y rotación | Fase 3 | Logs estructurados operativos |
| 7 | Documentar pasos de migración al NAS | Todas las anteriores | Guía de migración |

**Dependencia crítica:** Las aplicaciones cliente (Tauri y Android) no pueden desarrollarse ni probarse contra el servidor hasta que la Fase 3 esté completa y la IP del servidor sea conocida.

---

### Decisiones acordadas para este documento

- **Motor:** Jellyfin mediante Docker Compose.
- **Puerto:** 8096 (default).
- **Autenticación:** Nativa de Jellyfin, un usuario inicial.
- **Logs:** JSON estructurado, UTC, ISO 8601, con rotación y retención configurable.
- **Portabilidad:** Volúmenes externos para configuración, datos y medios; rutas parametrizadas mediante `.env`.

### Cuestiones aún pendientes

- Definir la IP estática que tendrá el PC en la LAN (o reserva de DHCP).
- Confirmar proveedores de metadatos preferidos (TheMovieDB, TheTVDB, etc.).
- Definir si se habilitará transcodificación por hardware en el PC (requiere GPU compatible).