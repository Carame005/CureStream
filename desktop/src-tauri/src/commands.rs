use crate::error::AppError;
use crate::media_paths::{self, MediaFolders};
use crate::series_layout;
use crate::models::{
    HealthStatus, MediaItem, PlaybackSession, PublicServerInfo, ServerConfig, SessionInfo,
};
use crate::state::{AppState, RuntimeSession};
use crate::storage;
use serde_json::json;
use std::fs::File;
use std::io::Write;
use std::time::Instant;
use tauri::{AppHandle, State};
use uuid::Uuid;
use zip::write::SimpleFileOptions;
use zip::ZipWriter;

fn correlation() -> String {
    format!("corr_{}", Uuid::new_v4().simple())
}

fn require_session(state: &AppState) -> Result<(SessionInfo, String), AppError> {
    let guard = state
        .session
        .lock()
        .map_err(|_| AppError::message("Estado interno bloqueado"))?;
    let session = guard.as_ref().ok_or(AppError::NotAuthenticated)?;
    Ok((session.info.clone(), session.token.clone()))
}

fn validate_server(host: &str, port: u16) -> Result<ServerConfig, AppError> {
    let host = host.trim();
    if host.is_empty() {
        return Err(AppError::message("Indica la IP o el nombre del servidor"));
    }
    if port == 0 {
        return Err(AppError::message("El puerto debe estar entre 1 y 65535"));
    }
    Ok(ServerConfig {
        host: host.to_string(),
        port,
    })
}

#[tauri::command]
pub fn get_saved_server(state: State<AppState>) -> Result<Option<ServerConfig>, AppError> {
    Ok(state.server.lock().ok().and_then(|guard| guard.clone()))
}

#[tauri::command]
pub fn get_session(state: State<AppState>) -> Result<Option<SessionInfo>, AppError> {
    Ok(state
        .session
        .lock()
        .ok()
        .and_then(|guard| guard.as_ref().map(|session| session.info.clone())))
}

#[tauri::command]
pub async fn save_server_config(
    app: AppHandle,
    state: State<'_, AppState>,
    host: String,
    port: u16,
) -> Result<PublicServerInfo, AppError> {
    let started = Instant::now();
    let corr = correlation();
    let server = validate_server(&host, port)?;
    let info = state.client.public_info(&server).await?;
    storage::save_server(&app, &server)?;
    if let Ok(mut guard) = state.server.lock() {
        *guard = Some(server.clone());
    }
    state.logger.log(
        "INFO",
        "tauri.backend",
        "op_server_config",
        &corr,
        "Servidor Jellyfin configurado",
        json!({ "server": server.base_url(), "version": info.version }),
        Some(started.elapsed().as_millis()),
        "success",
        None,
    );
    Ok(info)
}

#[tauri::command]
pub async fn test_connection(
    state: State<'_, AppState>,
    host: String,
    port: u16,
) -> Result<HealthStatus, AppError> {
    let server = validate_server(&host, port)?;
    Ok(state.client.health(&server).await)
}

#[tauri::command]
pub async fn login(
    app: AppHandle,
    state: State<'_, AppState>,
    username: String,
    password: String,
) -> Result<SessionInfo, AppError> {
    let started = Instant::now();
    let corr = correlation();
    let server = state
        .server
        .lock()
        .ok()
        .and_then(|guard| guard.clone())
        .ok_or(AppError::ServerNotConfigured)?;
    let device_id = state
        .device_id
        .lock()
        .map_err(|_| AppError::message("Estado interno bloqueado"))?
        .clone();
    match state
        .client
        .authenticate(&server, &device_id, username.trim(), &password)
        .await
    {
        Ok((token, user_id, name)) => {
            let session = SessionInfo {
                server: server.clone(),
                user_id,
                username: name,
                device_id,
            };
            storage::save_session(&app, &session, &token)?;
            if let Ok(mut guard) = state.session.lock() {
                *guard = Some(RuntimeSession {
                    info: session.clone(),
                    token,
                });
            }
            state.logger.log(
                "INFO",
                "tauri.backend.auth",
                "op_login",
                &corr,
                "Autenticación correcta",
                json!({ "server": server.base_url(), "userId": session.user_id }),
                Some(started.elapsed().as_millis()),
                "success",
                None,
            );
            Ok(session)
        }
        Err(err) => {
            state.logger.log(
                "ERROR",
                "tauri.backend.auth",
                "op_login",
                &corr,
                "Autenticación fallida",
                json!({ "server": server.base_url() }),
                Some(started.elapsed().as_millis()),
                "failure",
                Some(json!({ "code": "AUTH_FAILED", "message": err.to_string() })),
            );
            Err(err)
        }
    }
}

#[tauri::command]
pub fn logout(app: AppHandle, state: State<AppState>) -> Result<(), AppError> {
    storage::clear_session(&app)?;
    if let Ok(mut guard) = state.session.lock() {
        *guard = None;
    }
    state.logger.log(
        "INFO",
        "tauri.backend.auth",
        "op_logout",
        &correlation(),
        "Sesión cerrada",
        json!({}),
        None,
        "success",
        None,
    );
    Ok(())
}

#[tauri::command]
pub async fn get_views(state: State<'_, AppState>) -> Result<Vec<MediaItem>, AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .views(&session.server, &session.device_id, &token, &session.user_id)
        .await
}

#[tauri::command]
pub async fn get_library_items(
    state: State<'_, AppState>,
    parent_id: String,
) -> Result<Vec<MediaItem>, AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .items(
            &session.server,
            &session.device_id,
            &token,
            &session.user_id,
            &parent_id,
        )
        .await
}

#[tauri::command]
pub async fn get_boxsets(state: State<'_, AppState>) -> Result<Vec<MediaItem>, AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .boxsets(&session.server, &session.device_id, &token, &session.user_id)
        .await
}

#[tauri::command]
pub async fn get_latest(state: State<'_, AppState>) -> Result<Vec<MediaItem>, AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .latest(&session.server, &session.device_id, &token, &session.user_id)
        .await
}

#[tauri::command]
pub async fn get_resume(state: State<'_, AppState>) -> Result<Vec<MediaItem>, AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .resume(&session.server, &session.device_id, &token, &session.user_id)
        .await
}

#[tauri::command]
pub async fn search_items(
    state: State<'_, AppState>,
    term: String,
) -> Result<Vec<MediaItem>, AppError> {
    let trimmed = term.trim();
    if trimmed.is_empty() {
        return Ok(Vec::new());
    }
    let (session, token) = require_session(&state)?;
    state
        .client
        .search(
            &session.server,
            &session.device_id,
            &token,
            &session.user_id,
            trimmed,
        )
        .await
}

#[tauri::command]
pub async fn get_favorites(state: State<'_, AppState>) -> Result<Vec<MediaItem>, AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .favorites(&session.server, &session.device_id, &token, &session.user_id)
        .await
}

#[tauri::command]
pub async fn get_history(state: State<'_, AppState>) -> Result<Vec<MediaItem>, AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .history(&session.server, &session.device_id, &token, &session.user_id)
        .await
}

#[tauri::command]
pub async fn set_favorite(
    state: State<'_, AppState>,
    item_id: String,
    favorite: bool,
) -> Result<(), AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .set_favorite(
            &session.server,
            &session.device_id,
            &token,
            &session.user_id,
            &item_id,
            favorite,
        )
        .await
}

#[tauri::command]
pub async fn get_item(state: State<'_, AppState>, item_id: String) -> Result<MediaItem, AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .item(
            &session.server,
            &session.device_id,
            &token,
            &session.user_id,
            &item_id,
        )
        .await
}

#[tauri::command]
pub async fn get_seasons(
    state: State<'_, AppState>,
    series_id: String,
) -> Result<Vec<MediaItem>, AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .seasons(
            &session.server,
            &session.device_id,
            &token,
            &session.user_id,
            &series_id,
        )
        .await
}

#[tauri::command]
pub async fn get_episodes(
    state: State<'_, AppState>,
    series_id: String,
    season_id: String,
) -> Result<Vec<MediaItem>, AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .episodes(
            &session.server,
            &session.device_id,
            &token,
            &session.user_id,
            &series_id,
            &season_id,
        )
        .await
}

#[tauri::command]
pub async fn prepare_playback(
    state: State<'_, AppState>,
    item_id: String,
) -> Result<PlaybackSession, AppError> {
    let started = Instant::now();
    let corr = correlation();
    let (session, token) = require_session(&state)?;
    let item = state
        .client
        .item(
            &session.server,
            &session.device_id,
            &token,
            &session.user_id,
            &item_id,
        )
        .await?;
    let playback = state
        .client
        .playback(
            &session.server,
            &session.device_id,
            &token,
            &session.user_id,
            &item_id,
            item.playback_position_ticks,
        )
        .await?;
    let _ = state
        .client
        .report_playing(
            &session.server,
            &session.device_id,
            &token,
            "/Sessions/Playing",
            json!({
                "ItemId": item_id,
                "MediaSourceId": playback.media_source_id,
                "PlaySessionId": playback.play_session_id,
                "PositionTicks": playback.start_position_ticks,
                "CanSeek": true
            }),
        )
        .await;
    state.logger.log(
        "INFO",
        "tauri.backend.playback",
        "op_play",
        &corr,
        "Reproducción preparada",
        json!({ "itemId": item_id }),
        Some(started.elapsed().as_millis()),
        "success",
        None,
    );
    Ok(playback)
}

#[tauri::command]
pub async fn report_progress(
    state: State<'_, AppState>,
    item_id: String,
    media_source_id: String,
    play_session_id: String,
    position_ticks: i64,
    is_paused: bool,
) -> Result<(), AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .report_playing(
            &session.server,
            &session.device_id,
            &token,
            "/Sessions/Playing/Progress",
            json!({
                "ItemId": item_id,
                "MediaSourceId": media_source_id,
                "PlaySessionId": play_session_id,
                "PositionTicks": position_ticks,
                "IsPaused": is_paused,
                "CanSeek": true
            }),
        )
        .await
}

#[tauri::command]
pub async fn report_stopped(
    state: State<'_, AppState>,
    item_id: String,
    media_source_id: String,
    play_session_id: String,
    position_ticks: i64,
) -> Result<(), AppError> {
    let (session, token) = require_session(&state)?;
    state
        .client
        .report_playing(
            &session.server,
            &session.device_id,
            &token,
            "/Sessions/Playing/Stopped",
            json!({
                "ItemId": item_id,
                "MediaSourceId": media_source_id,
                "PlaySessionId": play_session_id,
                "PositionTicks": position_ticks
            }),
        )
        .await
}

#[tauri::command]
pub async fn check_health(state: State<'_, AppState>) -> Result<HealthStatus, AppError> {
    let server = state
        .server
        .lock()
        .ok()
        .and_then(|guard| guard.clone())
        .ok_or(AppError::ServerNotConfigured)?;
    Ok(state.client.health(&server).await)
}

#[tauri::command]
pub fn get_recent_logs(state: State<AppState>) -> Result<Vec<serde_json::Value>, AppError> {
    Ok(state.logger.recent(30))
}

#[tauri::command]
pub fn export_diagnostics(state: State<AppState>) -> Result<String, AppError> {
    let stamp = chrono::Utc::now().format("%Y%m%d-%H%M%S");
    let zip_path = state
        .logger
        .dir()
        .join(format!("curestream-diagnostico-{stamp}.zip"));
    let file = File::create(&zip_path).map_err(|err| AppError::message(err.to_string()))?;
    let mut zip = ZipWriter::new(file);
    let options = SimpleFileOptions::default();
    let log_path = state.logger.dir().join("curestream.log");
    if let Ok(bytes) = std::fs::read(&log_path) {
        zip.start_file("curestream.log", options)
            .map_err(|err| AppError::message(err.to_string()))?;
        zip.write_all(&bytes)
            .map_err(|err| AppError::message(err.to_string()))?;
    }
    let server = state.server.lock().ok().and_then(|guard| guard.clone());
    let summary = json!({
        "appVersion": env!("CARGO_PKG_VERSION"),
        "server": server.as_ref().map(|item| item.base_url()),
        "sessionActive": state.session.lock().ok().and_then(|guard| guard.as_ref().map(|_| true)).unwrap_or(false),
    });
    zip.start_file("diagnostico.json", options)
        .map_err(|err| AppError::message(err.to_string()))?;
    zip.write_all(summary.to_string().as_bytes())
        .map_err(|err| AppError::message(err.to_string()))?;
    zip.finish()
        .map_err(|err| AppError::message(err.to_string()))?;
    Ok(zip_path.to_string_lossy().to_string())
}

#[tauri::command]
pub fn get_media_folders() -> Result<MediaFolders, AppError> {
    media_paths::read_folders()
}

#[tauri::command]
pub async fn apply_media_folders(
    state: State<'_, AppState>,
    movies_path: String,
    series_path: String,
) -> Result<MediaFolders, AppError> {
    let folders = tauri::async_runtime::spawn_blocking(move || {
        media_paths::apply_folders(&movies_path, &series_path)
    })
    .await
    .map_err(|_| AppError::message("No se pudo aplicar las carpetas"))??;

    if let Ok((session, token)) = require_session(&state) {
        series_layout::sync(&state.client, &session, &token).await?;
    }
    Ok(folders)
}

#[tauri::command]
pub async fn sync_series_layout(state: State<'_, AppState>) -> Result<(), AppError> {
    let (session, token) = require_session(&state)?;
    series_layout::sync(&state.client, &session, &token).await
}
