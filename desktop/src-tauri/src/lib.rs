mod commands;
mod error;
mod http_client;
mod logger;
mod media_paths;
mod models;
mod series_layout;
mod state;
mod storage;

use crate::http_client::JellyfinClient;
use crate::logger::AppLogger;
use crate::state::{AppState, RuntimeSession};
use std::sync::Mutex;
use tauri::http::{header, StatusCode};
use tauri::Manager;
use url::Url;

const STREAM_CHUNK: usize = 2 * 1024 * 1024;

fn bounded_stream_range(range: Option<&str>) -> String {
    let raw = range.unwrap_or("bytes=0-").trim();
    let spec = raw.strip_prefix("bytes=").unwrap_or(raw);
    let (start_text, end_text) = spec.split_once('-').unwrap_or(("0", ""));
    let start = start_text.parse::<u64>().unwrap_or(0);
    let requested_end = end_text.parse::<u64>().ok();
    let max_end = start.saturating_add(STREAM_CHUNK as u64 - 1);
    let end = match requested_end {
        Some(end) if end >= start => end.min(max_end),
        _ => max_end,
    };
    format!("bytes={start}-{end}")
}

fn protocol_response(
    status: StatusCode,
    content_type: &str,
    extra: Vec<(header::HeaderName, String)>,
    body: Vec<u8>,
) -> tauri::http::Response<Vec<u8>> {
    let mut builder = tauri::http::Response::builder()
        .status(status)
        .header(header::CONTENT_TYPE, content_type)
        .header(header::ACCESS_CONTROL_ALLOW_ORIGIN, "*")
        .header(header::ACCEPT_RANGES, "bytes");
    for (name, value) in extra {
        builder = builder.header(name, value);
    }
    builder.body(body).unwrap_or_else(|_| {
        tauri::http::Response::builder()
            .status(StatusCode::INTERNAL_SERVER_ERROR)
            .body(Vec::new())
            .unwrap()
    })
}

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    tauri::Builder::default()
        .plugin(tauri_plugin_store::Builder::new().build())
        .plugin(tauri_plugin_dialog::init())
        .register_asynchronous_uri_scheme_protocol("curestream", |ctx, request, responder| {
            let app = ctx.app_handle().clone();
            tauri::async_runtime::spawn(async move {
                let response = handle_protocol(&app, request).await;
                responder.respond(response);
            });
        })
        .setup(|app| {
            let log_dir = app
                .path()
                .app_log_dir()
                .unwrap_or_else(|_| std::env::temp_dir().join("CureStream"));
            let logger = AppLogger::new(log_dir);
            let device_id = storage::load_device_id(app.handle()).unwrap_or_else(|_| {
                format!("curestream-desktop-{}", uuid::Uuid::new_v4().simple())
            });
            let server = storage::load_server(app.handle()).ok().flatten();
            let session = storage::load_session(app.handle())
                .ok()
                .flatten()
                .map(|(info, token)| RuntimeSession { info, token });
            logger.log(
                "INFO",
                "tauri.backend",
                "op_start",
                "corr_start",
                "Aplicación CureStream iniciada",
                serde_json::json!({ "hasServer": server.is_some(), "hasSession": session.is_some() }),
                None,
                "success",
                None,
            );
            app.manage(AppState {
                client: JellyfinClient::new(),
                logger,
                server: Mutex::new(server),
                session: Mutex::new(session),
                device_id: Mutex::new(device_id),
            });
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![
            commands::get_saved_server,
            commands::get_session,
            commands::save_server_config,
            commands::test_connection,
            commands::login,
            commands::logout,
            commands::get_views,
            commands::get_library_items,
            commands::get_boxsets,
            commands::get_latest,
            commands::get_resume,
            commands::search_items,
            commands::get_favorites,
            commands::get_history,
            commands::set_favorite,
            commands::get_item,
            commands::get_seasons,
            commands::get_episodes,
            commands::prepare_playback,
            commands::report_progress,
            commands::report_stopped,
            commands::check_health,
            commands::get_recent_logs,
            commands::export_diagnostics,
            commands::get_media_folders,
            commands::apply_media_folders,
            commands::sync_series_layout
        ])
        .run(tauri::generate_context!())
        .expect("error while running tauri application");
}

async fn handle_protocol(
    app: &tauri::AppHandle,
    request: tauri::http::Request<Vec<u8>>,
) -> tauri::http::Response<Vec<u8>> {
    let state = app.state::<AppState>();
    let session = match state.session.lock() {
        Ok(guard) => guard.as_ref().map(|item| (item.info.clone(), item.token.clone())),
        Err(_) => None,
    };
    let Some((info, token)) = session else {
        return protocol_response(
            StatusCode::UNAUTHORIZED,
            "text/plain",
            vec![],
            b"no session".to_vec(),
        );
    };

    let uri = request.uri().to_string();
    let parsed = match Url::parse(&uri) {
        Ok(url) => url,
        Err(_) => {
            return protocol_response(StatusCode::BAD_REQUEST, "text/plain", vec![], b"bad uri".to_vec())
        }
    };
    let path = parsed.path().trim_start_matches('/');
    let range = request
        .headers()
        .get(header::RANGE)
        .and_then(|value| value.to_str().ok())
        .map(str::to_string);

    let streaming = path.starts_with("stream/");
    let range = if streaming {
        Some(bounded_stream_range(range.as_deref()))
    } else {
        range
    };

    let target = if let Some(item_id) = path.strip_prefix("image/") {
        JellyfinClient::image_url(&info.server, item_id)
    } else if let Some(item_id) = path.strip_prefix("backdrop/") {
        JellyfinClient::backdrop_url(&info.server, item_id)
    } else if let Some(item_id) = path.strip_prefix("stream/") {
        let media_source_id = parsed
            .query_pairs()
            .find(|(key, _)| key == "mediaSourceId")
            .map(|(_, value)| value.to_string())
            .unwrap_or_else(|| item_id.to_string());
        let play_session_id = parsed
            .query_pairs()
            .find(|(key, _)| key == "playSessionId")
            .map(|(_, value)| value.to_string())
            .unwrap_or_default();
        JellyfinClient::stream_url(&info.server, item_id, &media_source_id, &play_session_id)
    } else {
        return protocol_response(StatusCode::NOT_FOUND, "text/plain", vec![], b"not found".to_vec());
    };

    let fetched = if streaming {
        state
            .client
            .fetch_bytes_limited(
                &target,
                &info.device_id,
                &token,
                range.as_deref(),
                Some(STREAM_CHUNK),
                std::time::Duration::from_secs(60),
            )
            .await
    } else {
        state
            .client
            .fetch_bytes(&target, &info.device_id, &token, range.as_deref())
            .await
    };

    match fetched {
        Ok((status, headers, bytes)) => {
            let content_type = headers
                .get(reqwest::header::CONTENT_TYPE)
                .and_then(|value| value.to_str().ok())
                .unwrap_or("application/octet-stream")
                .to_string();
            let mut extra = Vec::new();
            if let Some(value) = headers
                .get(reqwest::header::CONTENT_RANGE)
                .and_then(|value| value.to_str().ok())
            {
                extra.push((header::CONTENT_RANGE, value.to_string()));
            }
            extra.push((header::CONTENT_LENGTH, bytes.len().to_string()));
            let mapped = StatusCode::from_u16(status.as_u16()).unwrap_or(StatusCode::BAD_GATEWAY);
            protocol_response(mapped, &content_type, extra, bytes)
        }
        Err(_) => protocol_response(
            StatusCode::BAD_GATEWAY,
            "text/plain",
            vec![],
            b"upstream error".to_vec(),
        ),
    }
}
