# CureStream — guía para el agente

Ecosistema multimedia local con tres piezas: Jellyfin, cliente de escritorio y cliente Android.

## Antes de modificar

1. No cargues toda la documentación. Lee solo el archivo de conocimiento que corresponda a la tarea.
2. Los requisitos detallados están en `docs/planes/`. El conocimiento resume el estado real; si contradice un plan, prevalece lo implementado y hay que dejar constancia.
3. Si un dato no aparece en el repositorio ni en el conocimiento, indícalo. No lo inventes.

| Tarea | Leer |
|-------|------|
| Visión, objetivos, alcance o funcionalidades | `.cursor/knowledge/project.md` |
| Estructura, componentes o comunicación entre sistemas | `.cursor/knowledge/architecture.md` |
| Tecnologías, librerías o versiones | `.cursor/knowledge/dependencies.md` |
| Cambio de stack o de una decisión acordada | `.cursor/knowledge/decisions.md` |
| Historial de cambios | `.cursor/knowledge/changelog.md` |
| Requisitos de un componente | el plan correspondiente en `docs/planes/` |

`.cursor/knowledge/` está en `.gitignore`. Si esa carpeta no existe o está incompleta, analiza el workspace y `docs/planes/`, y deja constancia de lo que no se pueda verificar.

## Después de un cambio importante

Si el cambio es arquitectónico o técnico (alcance, estructura, dependencias, decisiones), actualiza solo el documento de conocimiento afectado y registra el cambio en `.cursor/knowledge/changelog.md`. No copies el mismo detalle en varios archivos.

## Arranque local

- Jellyfin: `infra/jellyfin` con `docker compose up -d`. Salud en `http://localhost:8096/health`. Las rutas de medios están en `.env` (`MOVIES_PATH`, `SERIES_PATH`) y también se pueden cambiar en la pantalla Carpetas del escritorio.
- Escritorio: `desktop` con `npm run tauri dev`. En esta máquina hace falta el entorno MSVC (`vcvars64.bat`) y el Windows SDK.
- Android: `mobile` con `gradlew.bat assembleDebug`.
