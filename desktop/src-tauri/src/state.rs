use crate::http_client::JellyfinClient;
use crate::logger::AppLogger;
use crate::models::{ServerConfig, SessionInfo};
use std::sync::Mutex;

pub struct RuntimeSession {
    pub info: SessionInfo,
    pub token: String,
}

pub struct AppState {
    pub client: JellyfinClient,
    pub logger: AppLogger,
    pub server: Mutex<Option<ServerConfig>>,
    pub session: Mutex<Option<RuntimeSession>>,
    pub device_id: Mutex<String>,
}
