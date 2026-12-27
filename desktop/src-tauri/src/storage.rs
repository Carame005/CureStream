use crate::error::AppError;
use crate::models::{ServerConfig, SessionInfo};
use serde_json::json;
use tauri::{AppHandle, Runtime};
use tauri_plugin_store::StoreExt;
use uuid::Uuid;

const STORE_FILE: &str = "session.json";

pub fn load_device_id<R: Runtime>(app: &AppHandle<R>) -> Result<String, AppError> {
    let store = app
        .store(STORE_FILE)
        .map_err(|err| AppError::message(err.to_string()))?;
    if let Some(value) = store.get("deviceId").and_then(|v| v.as_str().map(str::to_string)) {
        return Ok(value);
    }
    let device_id = format!("curestream-desktop-{}", Uuid::new_v4().simple());
    store.set("deviceId", json!(device_id));
    store
        .save()
        .map_err(|err| AppError::message(err.to_string()))?;
    Ok(device_id)
}

pub fn save_server<R: Runtime>(app: &AppHandle<R>, server: &ServerConfig) -> Result<(), AppError> {
    let store = app
        .store(STORE_FILE)
        .map_err(|err| AppError::message(err.to_string()))?;
    store.set("server", json!(server));
    store
        .save()
        .map_err(|err| AppError::message(err.to_string()))
}

pub fn load_server<R: Runtime>(app: &AppHandle<R>) -> Result<Option<ServerConfig>, AppError> {
    let store = app
        .store(STORE_FILE)
        .map_err(|err| AppError::message(err.to_string()))?;
    Ok(store
        .get("server")
        .and_then(|value| serde_json::from_value(value).ok()))
}

pub fn save_session<R: Runtime>(
    app: &AppHandle<R>,
    session: &SessionInfo,
    token: &str,
) -> Result<(), AppError> {
    let store = app
        .store(STORE_FILE)
        .map_err(|err| AppError::message(err.to_string()))?;
    store.set("session", json!(session));
    store.set("accessToken", json!(token));
    store
        .save()
        .map_err(|err| AppError::message(err.to_string()))
}

pub fn load_session<R: Runtime>(
    app: &AppHandle<R>,
) -> Result<Option<(SessionInfo, String)>, AppError> {
    let store = app
        .store(STORE_FILE)
        .map_err(|err| AppError::message(err.to_string()))?;
    let session = store
        .get("session")
        .and_then(|value| serde_json::from_value::<SessionInfo>(value).ok());
    let token = store
        .get("accessToken")
        .and_then(|value| value.as_str().map(str::to_string));
    Ok(match (session, token) {
        (Some(session), Some(token)) if !token.is_empty() => Some((session, token)),
        _ => None,
    })
}

pub fn clear_session<R: Runtime>(app: &AppHandle<R>) -> Result<(), AppError> {
    let store = app
        .store(STORE_FILE)
        .map_err(|err| AppError::message(err.to_string()))?;
    store.delete("session");
    store.delete("accessToken");
    store
        .save()
        .map_err(|err| AppError::message(err.to_string()))
}
