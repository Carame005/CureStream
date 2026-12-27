# Jellyfin — CureStream

Servidor multimedia local. Los clientes se conectan solo por la API REST en el puerto 8096.

## Requisitos

- Docker Desktop en marcha.
- Puerto 8096 libre.

## Arranque

1. Copiar `.env.example` a `.env` si `.env` no existe.
2. Ajustar `JELLYFIN_HOST_IP` a la IP actual del PC en la LAN.
3. Desde esta carpeta:

```powershell
docker compose up -d
```

4. Esperar a que `http://localhost:8096/health` responda `Healthy`.
5. Si el asistente no está completado, abrir `http://localhost:8096` y crear el usuario inicial y las bibliotecas. En este equipo el asistente ya se completó por la API de arranque. El usuario local y su contraseña están en `.local-credentials`, que no se versiona.

Jellyfin 12 exige la cabecera `Authorization: MediaBrowser Client="...", Device="...", DeviceId="...", Version="..."` en el login. La cabecera antigua `X-Emby-Authorization` no basta.

Rutas de biblioteca dentro del contenedor, con la configuración por defecto:

- Películas: `/media/peliculas`
- Series: `/media/series`

Las carpetas `media/peliculas` y `media/series` del repo están vacías a propósito. Hasta que haya archivos, Jellyfin puede arrancar pero no habrá títulos que escanear ni reproducir.

## Biblioteca real

Las rutas del host van en `.env`:

- `MOVIES_PATH` se monta en `/media/peliculas`
- `SERIES_PATH` se monta en `/media/series`

También se pueden elegir desde la app de escritorio, en **Carpetas**. Esa pantalla guarda las rutas, recrea el contenedor y pide un escaneo.

Estructura de series que entiende la aplicación:

```
Series/
  Precure/
    poster.jpg
    HeartCatch Precure/
      poster.jpg
      01.mp4
    Wonderful Precure!/
      poster.jpg
      01.mp4
  Otra serie suelta/
    poster.jpg
    Season 01/
      01.mp4
```

Una carpeta que contiene series es una saga. Jellyfin no puede leer esa capa si la biblioteca apunta a la carpeta padre, así que el escritorio, en el PC del servidor, apunta la biblioteca a cada saga y crea una colección con su nombre. Una serie puede tener los episodios sueltos o dentro de carpetas `Season 01`, `Temporada 1` o similar.

Después:

```powershell
docker compose up -d
```

## Red

Se usa red bridge con el puerto 8096 publicado. En Docker Desktop para Windows no se usa `network_mode: host`.

El acceso previsto en v1 es solo LAN. No abrir el puerto en el router.

En Windows, el perfil de red Privado tiene que permitir TCP entrante en el puerto 8096. Si el teléfono hace ping al PC pero la app no conecta, falta esa regla del firewall. En este equipo quedó la regla `CureStream Jellyfin 8096`.

## Logs

- Jellyfin escribe en `./logs` (`JELLYFIN_LOG_DIR=/logs`).
- Docker rota la salida del contenedor a 100 MB y 5 archivos.
- Jellyfin aplica su propia retención de logs. `JELLYFIN_LOG_RETENTION_DAYS` documenta el objetivo de 30 días; no es una variable nativa del servidor.

## Transcodificación

La transcodificación por hardware queda desactivada en v1. Jellyfin no soporta oficialmente el contenedor en un host Windows, y la aceleración por hardware es una de las funciones afectadas.

## Migración al NAS

1. Parar el contenedor: `docker compose down`.
2. Copiar `config/`, `cache/`, `logs/`, `docker-compose.yml` y `.env` al NAS.
3. Copiar o volver a montar la carpeta de medios y actualizar `MEDIA_PATH`.
4. Ajustar `JELLYFIN_HOST_IP` si la IP cambia.
5. En el NAS: `docker compose up -d`.
6. En los clientes, actualizar la IP del servidor si cambió.

## Parada

```powershell
docker compose down
```
