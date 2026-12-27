use crate::error::AppError;
use crate::models::{
    AuthResponse, HealthStatus, JellyfinItem, JellyfinPublicInfo, MediaItem, PlaybackInfoResponse,
    PlaybackSession, PublicServerInfo, QueryResult, ServerConfig,
};
use base64::engine::general_purpose::STANDARD as BASE64;
use base64::Engine;
use reqwest::header::{HeaderMap, HeaderValue, AUTHORIZATION, CONTENT_TYPE, RANGE};
use reqwest::{Client, StatusCode};
use serde::Deserialize;
use serde_json::json;
use std::path::Path;

const CLIENT_NAME: &str = "CureStreamDesktop";
const CLIENT_VERSION: &str = env!("CARGO_PKG_VERSION");
const ITEM_FIELDS: &str = "Overview,Path,PremiereDate,ProductionYear,PrimaryImageAspectRatio,Genres,RunTimeTicks,OfficialRating,DateCreated,BackdropImageTags,ParentBackdropItemId,ParentBackdropImageTags";

#[derive(Clone)]
pub struct JellyfinClient {
    http: Client,
}

impl JellyfinClient {
    pub fn new() -> Self {
        let http = Client::builder()
            .timeout(std::time::Duration::from_secs(20))
            .build()
            .expect("http client");
        Self { http }
    }

    fn auth_header(device_id: &str, token: Option<&str>) -> Result<HeaderValue, AppError> {
        let mut value = format!(
            "MediaBrowser Client=\"{CLIENT_NAME}\", Device=\"Windows\", DeviceId=\"{device_id}\", Version=\"{CLIENT_VERSION}\""
        );
        if let Some(token) = token {
            value.push_str(&format!(", Token=\"{token}\""));
        }
        HeaderValue::from_str(&value).map_err(|_| AppError::message("Cabecera de autenticación inválida"))
    }

    pub async fn public_info(&self, server: &ServerConfig) -> Result<PublicServerInfo, AppError> {
        let url = format!("{}/System/Info/Public", server.base_url());
        let response = self.http.get(url).send().await?;
        if !response.status().is_success() {
            return Err(AppError::message("Jellyfin respondió con un error"));
        }
        let info: JellyfinPublicInfo = response.json().await.map_err(|_| {
            AppError::message("La respuesta del servidor no es un Jellyfin reconocible")
        })?;
        Ok(PublicServerInfo {
            server_name: info.server_name,
            version: info.version,
            startup_wizard_completed: info.startup_wizard_completed,
        })
    }

    pub async fn health(&self, server: &ServerConfig) -> HealthStatus {
        let health_url = format!("{}/health", server.base_url());
        match self.http.get(health_url).send().await {
            Ok(response) if response.status().is_success() => {
                let health = response.text().await.unwrap_or_default();
                let info = self.public_info(server).await.ok();
                HealthStatus {
                    reachable: health == "Healthy",
                    health: Some(health.clone()),
                    server_name: info.as_ref().and_then(|item| item.server_name.clone()),
                    version: info.as_ref().and_then(|item| item.version.clone()),
                    message: if health == "Healthy" {
                        "Servidor disponible".into()
                    } else {
                        format!("El servidor respondió: {health}")
                    },
                }
            }
            _ => HealthStatus {
                reachable: false,
                health: None,
                server_name: None,
                version: None,
                message: "No se pudo conectar con Jellyfin".into(),
            },
        }
    }

    pub async fn authenticate(
        &self,
        server: &ServerConfig,
        device_id: &str,
        username: &str,
        password: &str,
    ) -> Result<(String, String, String), AppError> {
        let url = format!("{}/Users/AuthenticateByName", server.base_url());
        let mut headers = HeaderMap::new();
        headers.insert(AUTHORIZATION, Self::auth_header(device_id, None)?);
        headers.insert(CONTENT_TYPE, HeaderValue::from_static("application/json"));
        let response = self
            .http
            .post(url)
            .headers(headers)
            .json(&json!({ "Username": username, "Pw": password }))
            .send()
            .await?;
        if response.status() == StatusCode::UNAUTHORIZED || response.status() == StatusCode::FORBIDDEN
        {
            return Err(AppError::InvalidCredentials);
        }
        if !response.status().is_success() {
            return Err(AppError::message("No se pudo autenticar contra Jellyfin"));
        }
        let body: AuthResponse = response
            .json()
            .await
            .map_err(|_| AppError::message("Respuesta de autenticación inválida"))?;
        let token = body
            .access_token
            .filter(|value| !value.is_empty())
            .ok_or(AppError::InvalidCredentials)?;
        let user = body.user.ok_or(AppError::InvalidCredentials)?;
        let user_id = user.id.ok_or(AppError::InvalidCredentials)?;
        let name = user.name.unwrap_or_else(|| username.to_string());
        Ok((token, user_id, name))
    }

    async fn get_json<T: serde::de::DeserializeOwned>(
        &self,
        url: String,
        device_id: &str,
        token: &str,
    ) -> Result<T, AppError> {
        let mut headers = HeaderMap::new();
        headers.insert(AUTHORIZATION, Self::auth_header(device_id, Some(token))?);
        let response = self.http.get(url).headers(headers).send().await?;
        if response.status() == StatusCode::UNAUTHORIZED {
            return Err(AppError::Unauthorized);
        }
        if !response.status().is_success() {
            return Err(AppError::message(format!(
                "Jellyfin devolvió HTTP {}",
                response.status().as_u16()
            )));
        }
        response
            .json()
            .await
            .map_err(|_| AppError::message("No se pudo leer la respuesta de Jellyfin"))
    }

    pub async fn views(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
    ) -> Result<Vec<MediaItem>, AppError> {
        let url = format!("{}/UserViews?userId={user_id}", server.base_url());
        let result: QueryResult = self.get_json(url, device_id, token).await?;
        Ok(map_items(result.items))
    }

    pub async fn items(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
        parent_id: &str,
    ) -> Result<Vec<MediaItem>, AppError> {
        let url = format!(
            "{}/Items?userId={user_id}&parentId={parent_id}&fields={ITEM_FIELDS}&enableUserData=true&enableImages=true&sortBy=SortName",
            server.base_url()
        );
        let result: QueryResult = self.get_json(url, device_id, token).await?;
        Ok(map_items(result.items))
    }

    pub async fn latest(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
    ) -> Result<Vec<MediaItem>, AppError> {
        let url = format!(
            "{}/Items/Latest?userId={user_id}&limit=24&includeItemTypes=Movie,Series&fields={ITEM_FIELDS}&enableUserData=true&enableImages=true",
            server.base_url()
        );
        let items: Vec<JellyfinItem> = self.get_json(url, device_id, token).await?;
        Ok(items
            .into_iter()
            .filter_map(JellyfinItem::into_media)
            .filter(|item| item.item_type == "Series" || item.item_type == "Movie")
            .collect())
    }

    pub async fn item(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
        item_id: &str,
    ) -> Result<MediaItem, AppError> {
        let url = format!(
            "{}/Users/{user_id}/Items/{item_id}?fields={ITEM_FIELDS}",
            server.base_url()
        );
        let item: JellyfinItem = self.get_json(url, device_id, token).await?;
        item.into_media()
            .ok_or_else(|| AppError::message("El elemento no tiene identificador"))
    }

    pub async fn seasons(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
        series_id: &str,
    ) -> Result<Vec<MediaItem>, AppError> {
        let url = format!(
            "{}/Shows/{series_id}/Seasons?userId={user_id}&fields={ITEM_FIELDS}&enableUserData=true&enableImages=true",
            server.base_url()
        );
        let result: QueryResult = self.get_json(url, device_id, token).await?;
        Ok(map_items(result.items))
    }

    pub async fn episodes(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
        series_id: &str,
        season_id: &str,
    ) -> Result<Vec<MediaItem>, AppError> {
        let url = format!(
            "{}/Shows/{series_id}/Episodes?userId={user_id}&seasonId={season_id}&fields={ITEM_FIELDS}&enableUserData=true&enableImages=true",
            server.base_url()
        );
        let result: QueryResult = self.get_json(url, device_id, token).await?;
        Ok(map_items(result.items))
    }

    pub async fn playback(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
        item_id: &str,
        start_position_ticks: i64,
    ) -> Result<PlaybackSession, AppError> {
        let url = format!(
            "{}/Items/{item_id}/PlaybackInfo?userId={user_id}&startTimeTicks={start_position_ticks}&enableDirectPlay=true&enableDirectStream=true&enableTranscoding=true",
            server.base_url()
        );
        let mut headers = HeaderMap::new();
        headers.insert(AUTHORIZATION, Self::auth_header(device_id, Some(token))?);
        headers.insert(CONTENT_TYPE, HeaderValue::from_static("application/json"));
        let response = self
            .http
            .post(url)
            .headers(headers)
            .json(&json!({ "UserId": user_id }))
            .send()
            .await?;
        if response.status() == StatusCode::UNAUTHORIZED {
            return Err(AppError::Unauthorized);
        }
        if !response.status().is_success() {
            return Err(AppError::message("No se pudo preparar la reproducción"));
        }
        let info: PlaybackInfoResponse = response
            .json()
            .await
            .map_err(|_| AppError::message("PlaybackInfo inválido"))?;
        let source = info
            .media_sources
            .and_then(|sources| sources.into_iter().next())
            .ok_or_else(|| AppError::message("Jellyfin no devolvió una fuente de vídeo"))?;
        let media_source_id = source.id.unwrap_or_else(|| item_id.to_string());
        let play_session_id = info
            .play_session_id
            .unwrap_or_else(|| uuid::Uuid::new_v4().simple().to_string());
        let stream_url = format!(
            "http://curestream.localhost/stream/{item_id}?mediaSourceId={media_source_id}&playSessionId={play_session_id}"
        );
        Ok(PlaybackSession {
            item_id: item_id.to_string(),
            media_source_id,
            play_session_id,
            stream_url,
            start_position_ticks,
            run_time_ticks: None,
        })
    }

    pub async fn report_playing(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        path: &str,
        body: serde_json::Value,
    ) -> Result<(), AppError> {
        let url = format!("{}{path}", server.base_url());
        let mut headers = HeaderMap::new();
        headers.insert(AUTHORIZATION, Self::auth_header(device_id, Some(token))?);
        headers.insert(CONTENT_TYPE, HeaderValue::from_static("application/json"));
        let response = self.http.post(url).headers(headers).json(&body).send().await?;
        if response.status() == StatusCode::UNAUTHORIZED {
            return Err(AppError::Unauthorized);
        }
        if !response.status().is_success() {
            return Err(AppError::message("No se pudo sincronizar el progreso"));
        }
        Ok(())
    }

    pub async fn fetch_bytes(
        &self,
        url: &str,
        device_id: &str,
        token: &str,
        range: Option<&str>,
    ) -> Result<(StatusCode, HeaderMap, Vec<u8>), AppError> {
        self.fetch_bytes_limited(url, device_id, token, range, None, std::time::Duration::from_secs(20))
            .await
    }

    pub async fn fetch_bytes_limited(
        &self,
        url: &str,
        device_id: &str,
        token: &str,
        range: Option<&str>,
        max_bytes: Option<usize>,
        timeout: std::time::Duration,
    ) -> Result<(StatusCode, HeaderMap, Vec<u8>), AppError> {
        let mut headers = HeaderMap::new();
        headers.insert(AUTHORIZATION, Self::auth_header(device_id, Some(token))?);
        if let Some(range) = range {
            if let Ok(value) = HeaderValue::from_str(range) {
                headers.insert(RANGE, value);
            }
        }
        let mut response = self
            .http
            .get(url)
            .headers(headers)
            .timeout(timeout)
            .send()
            .await?;
        let status = response.status();
        let response_headers = response.headers().clone();
        let mut bytes = Vec::new();
        while let Some(chunk) = response.chunk().await? {
            bytes.extend_from_slice(&chunk);
            if let Some(max_bytes) = max_bytes {
                if bytes.len() >= max_bytes {
                    bytes.truncate(max_bytes);
                    break;
                }
            }
        }
        Ok((status, response_headers, bytes))
    }

    pub async fn refresh_library(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
    ) -> Result<(), AppError> {
        let url = format!("{}/Library/Refresh", server.base_url());
        let mut headers = HeaderMap::new();
        headers.insert(AUTHORIZATION, Self::auth_header(device_id, Some(token))?);
        let response = self.http.post(url).headers(headers).send().await?;
        if response.status() == StatusCode::UNAUTHORIZED || response.status() == StatusCode::FORBIDDEN {
            return Err(AppError::message(
                "Las carpetas se aplicaron, pero este usuario no puede escanear la biblioteca",
            ));
        }
        if !response.status().is_success() {
            return Err(AppError::message("No se pudo iniciar el escaneo de la biblioteca"));
        }
        Ok(())
    }

    pub async fn ensure_series_paths(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        desired: &[String],
    ) -> Result<bool, AppError> {
        let folders = self.virtual_folders(server, device_id, token).await?;
        let series = folders
            .into_iter()
            .find(|folder| folder.name.as_deref() == Some("Series"))
            .ok_or_else(|| AppError::message("No se encontró la biblioteca Series"))?;
        let current = series.locations.unwrap_or_default();
        let mut changed = false;
        for path in &current {
            if !desired.iter().any(|wanted| wanted == path) {
                self.remove_series_path(server, device_id, token, path).await?;
                changed = true;
            }
        }
        for path in desired {
            if !current.iter().any(|existing| existing == path) {
                self.add_series_path(server, device_id, token, path).await?;
                changed = true;
            }
        }
        Ok(changed)
    }

    pub async fn wait_for_library_scan(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
    ) -> Result<(), AppError> {
        tokio::time::sleep(std::time::Duration::from_secs(2)).await;
        let mut seen_running = false;
        for attempt in 0..40 {
            let tasks: Vec<ScheduledTask> = self
                .get_json(
                    format!("{}/ScheduledTasks", server.base_url()),
                    device_id,
                    token,
                )
                .await?;
            let scan = tasks
                .into_iter()
                .find(|task| task.key.as_deref() == Some("RefreshLibrary"));
            match scan.and_then(|task| task.state).as_deref() {
                Some("Running") => seen_running = true,
                Some(_) if seen_running || attempt >= 3 => return Ok(()),
                _ => {}
            }
            tokio::time::sleep(std::time::Duration::from_secs(3)).await;
        }
        Err(AppError::message(
            "Jellyfin no terminó de escanear las series a tiempo",
        ))
    }

    pub async fn boxsets(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
    ) -> Result<Vec<MediaItem>, AppError> {
        let url = format!(
            "{}/Items?userId={user_id}&recursive=true&includeItemTypes=BoxSet&fields={ITEM_FIELDS}&enableUserData=true&enableImages=true&sortBy=SortName",
            server.base_url()
        );
        let result: QueryResult = self.get_json(url, device_id, token).await?;
        Ok(map_items(result.items))
    }

    pub async fn series_items(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
    ) -> Result<Vec<MediaItem>, AppError> {
        let url = format!(
            "{}/Items?userId={user_id}&recursive=true&includeItemTypes=Series&fields=Path,Overview,PremiereDate,ProductionYear&enableImages=true",
            server.base_url()
        );
        let result: QueryResult = self.get_json(url, device_id, token).await?;
        Ok(map_items(result.items))
    }

    pub async fn item_exists(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
        item_id: &str,
    ) -> bool {
        self.item(server, device_id, token, user_id, item_id)
            .await
            .is_ok()
    }

    pub async fn find_collection(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
        name: &str,
    ) -> Result<Option<String>, AppError> {
        let url = format!(
            "{}/Items?userId={user_id}&recursive=true&includeItemTypes=BoxSet&fields=Path",
            server.base_url()
        );
        let result: QueryResult = self.get_json(url, device_id, token).await?;
        Ok(result.items.unwrap_or_default().into_iter().find_map(|item| {
            if item.name.as_deref() == Some(name) {
                item.id
            } else {
                None
            }
        }))
    }

    pub async fn create_collection(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        name: &str,
        ids: &[String],
    ) -> Result<String, AppError> {
        let url = format!(
            "{}/Collections?name={}&ids={}",
            server.base_url(),
            urlencoding_lite(name),
            ids.join(",")
        );
        let created: CollectionCreated = self.post_json(url, device_id, token).await?;
        created
            .id
            .ok_or_else(|| AppError::message("Jellyfin no devolvió la saga creada"))
    }

    pub async fn replace_collection_items(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
        collection_id: &str,
        ids: &[String],
    ) -> Result<(), AppError> {
        let current = self
            .items(server, device_id, token, user_id, collection_id)
            .await?;
        let current_ids: Vec<String> = current.iter().map(|item| item.id.clone()).collect();
        let missing: Vec<&str> = ids
            .iter()
            .filter(|id| !current_ids.iter().any(|existing| existing == *id))
            .map(String::as_str)
            .collect();
        let extra: Vec<&str> = current_ids
            .iter()
            .filter(|id| !ids.iter().any(|wanted| wanted == *id))
            .map(String::as_str)
            .collect();
        if !missing.is_empty() {
            let url = format!(
                "{}/Collections/{collection_id}/Items?ids={}",
                server.base_url(),
                missing.join(",")
            );
            self.post_empty(url, device_id, token).await?;
        }
        if !extra.is_empty() {
            let url = format!(
                "{}/Collections/{collection_id}/Items?ids={}",
                server.base_url(),
                extra.join(",")
            );
            self.delete_empty(url, device_id, token).await?;
        }
        Ok(())
    }

    pub async fn upload_primary_image(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        item_id: &str,
        image_path: &Path,
    ) -> Result<(), AppError> {
        let bytes = std::fs::read(image_path).map_err(|err| AppError::message(err.to_string()))?;
        let encoded = BASE64.encode(bytes);
        let mime = match image_path
            .extension()
            .and_then(|ext| ext.to_str())
            .unwrap_or("")
            .to_ascii_lowercase()
            .as_str()
        {
            "png" => "image/png",
            _ => "image/jpeg",
        };
        let url = format!("{}/Items/{item_id}/Images/Primary", server.base_url());
        let mut headers = HeaderMap::new();
        headers.insert(AUTHORIZATION, Self::auth_header(device_id, Some(token))?);
        headers.insert(
            CONTENT_TYPE,
            HeaderValue::from_str(mime).map_err(|_| AppError::message("Tipo de imagen inválido"))?,
        );
        let response = self.http.post(url).headers(headers).body(encoded).send().await?;
        if response.status() == StatusCode::UNAUTHORIZED || response.status() == StatusCode::FORBIDDEN {
            return Err(AppError::message(
                "Este usuario no puede actualizar la carátula de la saga",
            ));
        }
        if !response.status().is_success() {
            return Err(AppError::message("No se pudo guardar la carátula de la saga"));
        }
        Ok(())
    }

    pub async fn delete_item(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        item_id: &str,
    ) -> Result<(), AppError> {
        let url = format!("{}/Items/{item_id}", server.base_url());
        self.delete_empty(url, device_id, token).await
    }

    async fn virtual_folders(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
    ) -> Result<Vec<VirtualFolder>, AppError> {
        self.get_json(
            format!("{}/Library/VirtualFolders", server.base_url()),
            device_id,
            token,
        )
        .await
    }

    async fn add_series_path(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        path: &str,
    ) -> Result<(), AppError> {
        let url = format!(
            "{}/Library/VirtualFolders/Paths?refreshLibrary=false",
            server.base_url()
        );
        self.post_body(
            url,
            device_id,
            token,
            json!({ "Name": "Series", "Path": path }),
        )
        .await
    }

    async fn remove_series_path(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        path: &str,
    ) -> Result<(), AppError> {
        let url = format!(
            "{}/Library/VirtualFolders/Paths?name=Series&path={}&refreshLibrary=false",
            server.base_url(),
            urlencoding_lite(path)
        );
        self.delete_empty(url, device_id, token).await
    }

    async fn post_json<T: serde::de::DeserializeOwned>(
        &self,
        url: String,
        device_id: &str,
        token: &str,
    ) -> Result<T, AppError> {
        let mut headers = HeaderMap::new();
        headers.insert(AUTHORIZATION, Self::auth_header(device_id, Some(token))?);
        let response = self.http.post(url).headers(headers).send().await?;
        self.read_json(response).await
    }

    async fn post_body(
        &self,
        url: String,
        device_id: &str,
        token: &str,
        body: serde_json::Value,
    ) -> Result<(), AppError> {
        let mut headers = HeaderMap::new();
        headers.insert(AUTHORIZATION, Self::auth_header(device_id, Some(token))?);
        headers.insert(CONTENT_TYPE, HeaderValue::from_static("application/json"));
        let response = self
            .http
            .post(url)
            .headers(headers)
            .json(&body)
            .send()
            .await?;
        self.expect_success(response, "Jellyfin rechazó el cambio de carpetas")
            .await
    }

    async fn post_empty(&self, url: String, device_id: &str, token: &str) -> Result<(), AppError> {
        let mut headers = HeaderMap::new();
        headers.insert(AUTHORIZATION, Self::auth_header(device_id, Some(token))?);
        let response = self.http.post(url).headers(headers).send().await?;
        self.expect_success(response, "Jellyfin rechazó la actualización de la saga")
            .await
    }

    async fn delete_empty(&self, url: String, device_id: &str, token: &str) -> Result<(), AppError> {
        let mut headers = HeaderMap::new();
        headers.insert(AUTHORIZATION, Self::auth_header(device_id, Some(token))?);
        let response = self.http.delete(url).headers(headers).send().await?;
        self.expect_success(response, "Jellyfin rechazó el cambio de carpetas")
            .await
    }

    async fn read_json<T: serde::de::DeserializeOwned>(
        &self,
        response: reqwest::Response,
    ) -> Result<T, AppError> {
        if response.status() == StatusCode::UNAUTHORIZED {
            return Err(AppError::Unauthorized);
        }
        if !response.status().is_success() {
            return Err(AppError::message(format!(
                "Jellyfin devolvió HTTP {}",
                response.status().as_u16()
            )));
        }
        response
            .json()
            .await
            .map_err(|_| AppError::message("No se pudo leer la respuesta de Jellyfin"))
    }

    async fn expect_success(
        &self,
        response: reqwest::Response,
        message: &str,
    ) -> Result<(), AppError> {
        if response.status() == StatusCode::UNAUTHORIZED || response.status() == StatusCode::FORBIDDEN
        {
            return Err(AppError::message(
                "Este usuario no puede organizar las sagas. Entra con el usuario administrador.",
            ));
        }
        if !response.status().is_success() {
            return Err(AppError::message(message));
        }
        Ok(())
    }

    pub fn image_url(server: &ServerConfig, item_id: &str) -> String {
        format!(
            "{}/Items/{item_id}/Images/Primary?maxWidth=480&quality=90",
            server.base_url()
        )
    }

    pub fn backdrop_url(server: &ServerConfig, item_id: &str) -> String {
        format!(
            "{}/Items/{item_id}/Images/Backdrop/0?maxWidth=1280&quality=85",
            server.base_url()
        )
    }

    pub async fn resume(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
    ) -> Result<Vec<MediaItem>, AppError> {
        let url = format!(
            "{}/Users/{user_id}/Items/Resume?limit=16&mediaTypes=Video&fields={ITEM_FIELDS}&enableUserData=true&enableImages=true",
            server.base_url()
        );
        let result: QueryResult = self.get_json(url, device_id, token).await?;
        Ok(map_items(result.items))
    }

    pub async fn search(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
        term: &str,
    ) -> Result<Vec<MediaItem>, AppError> {
        let encoded = urlencoding_lite(term);
        let url = format!(
            "{}/Items?userId={user_id}&searchTerm={encoded}&recursive=true&includeItemTypes=Movie,Series,BoxSet&limit=40&fields={ITEM_FIELDS}&enableUserData=true&enableImages=true",
            server.base_url()
        );
        let result: QueryResult = self.get_json(url, device_id, token).await?;
        Ok(map_items(result.items))
    }

    pub async fn favorites(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
    ) -> Result<Vec<MediaItem>, AppError> {
        let url = format!(
            "{}/Items?userId={user_id}&recursive=true&filters=IsFavorite&includeItemTypes=Movie,Series,BoxSet&fields={ITEM_FIELDS}&enableUserData=true&enableImages=true&sortBy=SortName",
            server.base_url()
        );
        let result: QueryResult = self.get_json(url, device_id, token).await?;
        Ok(map_items(result.items))
    }

    pub async fn history(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
    ) -> Result<Vec<MediaItem>, AppError> {
        let url = format!(
            "{}/Items?userId={user_id}&recursive=true&filters=IsPlayed&includeItemTypes=Movie,Episode&sortBy=DatePlayed&sortOrder=Descending&limit=60&fields={ITEM_FIELDS}&enableUserData=true&enableImages=true",
            server.base_url()
        );
        let result: QueryResult = self.get_json(url, device_id, token).await?;
        Ok(map_items(result.items))
    }

    pub async fn set_favorite(
        &self,
        server: &ServerConfig,
        device_id: &str,
        token: &str,
        user_id: &str,
        item_id: &str,
        favorite: bool,
    ) -> Result<(), AppError> {
        let url = format!(
            "{}/Users/{user_id}/FavoriteItems/{item_id}",
            server.base_url()
        );
        if favorite {
            self.post_empty(url, device_id, token).await
        } else {
            self.delete_empty(url, device_id, token).await
        }
    }

    pub fn stream_url(
        server: &ServerConfig,
        item_id: &str,
        media_source_id: &str,
        play_session_id: &str,
    ) -> String {
        format!(
            "{}/Videos/{item_id}/stream?static=true&mediaSourceId={media_source_id}&playSessionId={play_session_id}",
            server.base_url()
        )
    }
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "PascalCase")]
struct VirtualFolder {
    name: Option<String>,
    locations: Option<Vec<String>>,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "PascalCase")]
struct ScheduledTask {
    key: Option<String>,
    state: Option<String>,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "PascalCase")]
struct CollectionCreated {
    id: Option<String>,
}

fn urlencoding_lite(value: &str) -> String {
    let mut encoded = String::new();
    for byte in value.bytes() {
        match byte {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                encoded.push(byte as char)
            }
            _ => encoded.push_str(&format!("%{byte:02X}")),
        }
    }
    encoded
}

fn map_items(items: Option<Vec<JellyfinItem>>) -> Vec<MediaItem> {
    items
        .unwrap_or_default()
        .into_iter()
        .filter_map(JellyfinItem::into_media)
        .collect()
}
