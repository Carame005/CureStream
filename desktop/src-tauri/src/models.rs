use serde::{Deserialize, Serialize};
use serde_json::Value;

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ServerConfig {
    pub host: String,
    pub port: u16,
}

impl ServerConfig {
    pub fn base_url(&self) -> String {
        format!("http://{}:{}", self.host.trim(), self.port)
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SessionInfo {
    pub server: ServerConfig,
    pub user_id: String,
    pub username: String,
    pub device_id: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PublicServerInfo {
    pub server_name: Option<String>,
    pub version: Option<String>,
    pub startup_wizard_completed: Option<bool>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct MediaItem {
    pub id: String,
    pub name: String,
    pub item_type: String,
    pub overview: Option<String>,
    pub year: Option<i32>,
    pub premiere_date: Option<String>,
    pub path: Option<String>,
    pub series_name: Option<String>,
    pub series_id: Option<String>,
    pub season_id: Option<String>,
    pub index_number: Option<i32>,
    pub parent_index_number: Option<i32>,
    pub playback_position_ticks: i64,
    pub played: bool,
    pub collection_type: Option<String>,
    pub child_count: Option<i32>,
    pub has_primary_image: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PlaybackSession {
    pub item_id: String,
    pub media_source_id: String,
    pub play_session_id: String,
    pub stream_url: String,
    pub start_position_ticks: i64,
    pub run_time_ticks: Option<i64>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct HealthStatus {
    pub reachable: bool,
    pub health: Option<String>,
    pub server_name: Option<String>,
    pub version: Option<String>,
    pub message: String,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "PascalCase")]
pub struct JellyfinPublicInfo {
    pub server_name: Option<String>,
    pub version: Option<String>,
    pub startup_wizard_completed: Option<bool>,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "PascalCase")]
pub struct AuthResponse {
    pub access_token: Option<String>,
    pub user: Option<AuthUser>,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "PascalCase")]
pub struct AuthUser {
    pub id: Option<String>,
    pub name: Option<String>,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "PascalCase")]
pub struct QueryResult {
    pub items: Option<Vec<JellyfinItem>>,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "PascalCase")]
pub struct JellyfinItem {
    pub id: Option<String>,
    pub name: Option<String>,
    #[serde(rename = "Type")]
    pub item_type: Option<String>,
    pub overview: Option<String>,
    pub production_year: Option<i32>,
    pub premiere_date: Option<String>,
    pub path: Option<String>,
    pub series_name: Option<String>,
    pub series_id: Option<String>,
    pub season_id: Option<String>,
    pub index_number: Option<i32>,
    pub parent_index_number: Option<i32>,
    pub collection_type: Option<String>,
    pub child_count: Option<i32>,
    pub image_tags: Option<Value>,
    pub user_data: Option<UserData>,
    pub run_time_ticks: Option<i64>,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "PascalCase")]
pub struct UserData {
    pub playback_position_ticks: Option<i64>,
    pub played: Option<bool>,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "PascalCase")]
pub struct PlaybackInfoResponse {
    pub media_sources: Option<Vec<MediaSource>>,
    pub play_session_id: Option<String>,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "PascalCase")]
pub struct MediaSource {
    pub id: Option<String>,
    pub container: Option<String>,
    pub supports_direct_play: Option<bool>,
    pub supports_direct_stream: Option<bool>,
    pub transcoding_url: Option<String>,
}

impl JellyfinItem {
    pub fn into_media(self) -> Option<MediaItem> {
        let id = self.id?;
        let has_primary_image = self
            .image_tags
            .as_ref()
            .and_then(|tags| tags.get("Primary"))
            .is_some();
        Some(MediaItem {
            id,
            name: self.name.unwrap_or_else(|| "Sin título".into()),
            item_type: self.item_type.unwrap_or_else(|| "Unknown".into()),
            overview: self.overview,
            year: self.production_year,
            premiere_date: self.premiere_date,
            path: self.path,
            series_name: self.series_name,
            series_id: self.series_id,
            season_id: self.season_id,
            index_number: self.index_number,
            parent_index_number: self.parent_index_number,
            playback_position_ticks: self
                .user_data
                .as_ref()
                .and_then(|data| data.playback_position_ticks)
                .unwrap_or(0),
            played: self
                .user_data
                .as_ref()
                .and_then(|data| data.played)
                .unwrap_or(false),
            collection_type: self.collection_type,
            child_count: self.child_count,
            has_primary_image,
        })
    }
}
