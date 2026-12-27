use crate::error::AppError;
use crate::http_client::JellyfinClient;
use crate::media_paths;
use crate::models::SessionInfo;
use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, HashSet};
use std::fs;
use std::path::{Path, PathBuf};
use std::process::Command;

const SERIES_MOUNT: &str = "/media/series";
const LOOSE_MOUNT: &str = "/cache/series-index";
const VIDEO_EXTS: &[&str] = &[
    "mp4", "mkv", "avi", "mov", "wmv", "m4v", "webm", "mpg", "mpeg", "ts", "m2ts",
];
const POSTER_NAMES: &[&str] = &[
    "poster.jpg",
    "poster.png",
    "folder.jpg",
    "folder.png",
    "cover.jpg",
    "cover.png",
];

#[derive(Debug, Clone, PartialEq, Eq)]
enum FolderKind {
    Series,
    Saga,
    Other,
}

#[derive(Debug, Default)]
pub struct SeriesLayout {
    pub sagas: Vec<SagaFolder>,
    pub loose_series: Vec<String>,
}

#[derive(Debug, Clone)]
pub struct SagaFolder {
    pub name: String,
    pub poster: Option<PathBuf>,
}

#[derive(Debug, Default, Serialize, Deserialize)]
struct SagaCollections {
    #[serde(default)]
    collections: BTreeMap<String, String>,
}

pub async fn sync(
    client: &JellyfinClient,
    session: &SessionInfo,
    token: &str,
) -> Result<(), AppError> {
    let layout = read_layout()?;
    prepare_loose_index(&layout)?;
    let desired = desired_paths(&layout);
    let changed = client
        .ensure_series_paths(&session.server, &session.device_id, token, &desired)
        .await?;
    if changed {
        client
            .refresh_library(&session.server, &session.device_id, token)
            .await?;
        client
            .wait_for_library_scan(&session.server, &session.device_id, token)
            .await?;
    }
    reconcile_collections(client, session, token, &layout).await
}

pub fn read_layout() -> Result<SeriesLayout, AppError> {
    let folders = media_paths::read_folders()?;
    let root = resolve_series_root(&folders.series_path)?;
    let mut layout = SeriesLayout::default();
    let entries = fs::read_dir(&root).map_err(|err| AppError::message(err.to_string()))?;
    for entry in entries {
        let entry = entry.map_err(|err| AppError::message(err.to_string()))?;
        let path = entry.path();
        if !path.is_dir() || is_link(&path) {
            continue;
        }
        let name = entry.file_name().to_string_lossy().to_string();
        if name.starts_with('.') || name.starts_with("_curestream") {
            continue;
        }
        match classify(&path, 0) {
            FolderKind::Saga => layout.sagas.push(SagaFolder {
                poster: find_poster(&path),
                name,
            }),
            FolderKind::Series => layout.loose_series.push(name),
            FolderKind::Other => {}
        }
    }
    layout.sagas.sort_by(|a, b| a.name.cmp(&b.name));
    layout.loose_series.sort();
    Ok(layout)
}

fn desired_paths(layout: &SeriesLayout) -> Vec<String> {
    if layout.sagas.is_empty() {
        return vec![SERIES_MOUNT.to_string()];
    }
    let mut paths: Vec<String> = layout
        .sagas
        .iter()
        .map(|saga| format!("{SERIES_MOUNT}/{}", saga.name))
        .collect();
    if !layout.loose_series.is_empty() {
        paths.push(LOOSE_MOUNT.to_string());
    }
    paths
}

fn prepare_loose_index(layout: &SeriesLayout) -> Result<(), AppError> {
    if layout.sagas.is_empty() || layout.loose_series.is_empty() {
        let _ = docker_sh("rm -rf /cache/series-index");
        return Ok(());
    }
    let mut script = String::from("rm -rf /cache/series-index && mkdir -p /cache/series-index");
    for name in &layout.loose_series {
        script.push_str(&format!(
            " && ln -s {} {}",
            sh_quote(&format!("{SERIES_MOUNT}/{name}")),
            sh_quote(&format!("{LOOSE_MOUNT}/{name}"))
        ));
    }
    docker_sh(&script)
}

async fn reconcile_collections(
    client: &JellyfinClient,
    session: &SessionInfo,
    token: &str,
    layout: &SeriesLayout,
) -> Result<(), AppError> {
    let series = client
        .series_items(&session.server, &session.device_id, token, &session.user_id)
        .await?;
    let mut stored = read_collections()?;
    let mut seen = HashSet::new();

    for saga in &layout.sagas {
        seen.insert(saga.name.clone());
        let prefix = format!("{SERIES_MOUNT}/{}/", saga.name);
        let ids: Vec<String> = series
            .iter()
            .filter(|item| {
                item.path
                    .as_deref()
                    .map(|path| path.replace('\\', "/").starts_with(&prefix))
                    .unwrap_or(false)
            })
            .map(|item| item.id.clone())
            .collect();
        if ids.is_empty() {
            continue;
        }
        let collection_id = match stored.collections.get(&saga.name) {
            Some(id) if client.item_exists(&session.server, &session.device_id, token, &session.user_id, id).await => {
                id.clone()
            }
            _ => {
                if let Some(existing) = client
                    .find_collection(&session.server, &session.device_id, token, &session.user_id, &saga.name)
                    .await?
                {
                    existing
                } else {
                    client
                        .create_collection(&session.server, &session.device_id, token, &saga.name, &ids)
                        .await?
                }
            }
        };
        client
            .replace_collection_items(
                &session.server,
                &session.device_id,
                token,
                &session.user_id,
                &collection_id,
                &ids,
            )
            .await?;
        if let Some(poster) = &saga.poster {
            client
                .upload_primary_image(&session.server, &session.device_id, token, &collection_id, poster)
                .await?;
        }
        stored.collections.insert(saga.name.clone(), collection_id);
    }

    let stale: Vec<String> = stored
        .collections
        .keys()
        .filter(|name| !seen.contains(*name))
        .cloned()
        .collect();
    for name in stale {
        if let Some(id) = stored.collections.remove(&name) {
            let _ = client
                .delete_item(&session.server, &session.device_id, token, &id)
                .await;
        }
    }
    write_collections(&stored)
}

fn resolve_series_root(series_path: &str) -> Result<PathBuf, AppError> {
    let dir = media_paths::jellyfin_dir()?;
    let candidate = if Path::new(series_path).is_absolute() {
        PathBuf::from(series_path)
    } else {
        dir.join(series_path)
    };
    if !candidate.is_dir() {
        return Err(AppError::message(format!(
            "La carpeta de series no existe: {series_path}"
        )));
    }
    Ok(candidate)
}

fn classify(path: &Path, depth: usize) -> FolderKind {
    if depth > 4 || !path.is_dir() {
        return FolderKind::Other;
    }
    if has_video(path) {
        return FolderKind::Series;
    }
    let children = child_dirs(path);
    if children.iter().any(|child| is_season_dir(&child.0)) {
        return FolderKind::Series;
    }
    let mut series = 0;
    let mut sagas = 0;
    for (_, child) in &children {
        match classify(child, depth + 1) {
            FolderKind::Series => series += 1,
            FolderKind::Saga => sagas += 1,
            FolderKind::Other => {}
        }
    }
    if series > 0 || sagas > 0 {
        FolderKind::Saga
    } else {
        FolderKind::Other
    }
}

fn child_dirs(path: &Path) -> Vec<(String, PathBuf)> {
    let mut dirs = Vec::new();
    let Ok(entries) = fs::read_dir(path) else {
        return dirs;
    };
    for entry in entries.flatten() {
        let child = entry.path();
        if child.is_dir() && !is_link(&child) {
            dirs.push((entry.file_name().to_string_lossy().to_string(), child));
        }
    }
    dirs
}

fn has_video(path: &Path) -> bool {
    let Ok(entries) = fs::read_dir(path) else {
        return false;
    };
    entries.flatten().any(|entry| {
        let child = entry.path();
        child.is_file()
            && child
                .extension()
                .and_then(|ext| ext.to_str())
                .map(|ext| VIDEO_EXTS.iter().any(|known| ext.eq_ignore_ascii_case(known)))
                .unwrap_or(false)
    })
}

fn is_season_dir(name: &str) -> bool {
    let lower = name.trim().to_lowercase();
    if lower == "specials" || lower == "extras" || lower == "season" || lower == "temporada" {
        return true;
    }
    for prefix in ["season ", "temporada ", "season", "temporada"] {
        if let Some(rest) = lower.strip_prefix(prefix) {
            let rest = rest.trim();
            if !rest.is_empty() && rest.chars().all(|ch| ch.is_ascii_digit()) {
                return true;
            }
        }
    }
    let bytes = lower.as_bytes();
    bytes.len() >= 2
        && bytes[0] == b's'
        && bytes[1..].iter().all(|ch| ch.is_ascii_digit())
}

fn find_poster(path: &Path) -> Option<PathBuf> {
    POSTER_NAMES
        .iter()
        .map(|name| path.join(name))
        .find(|candidate| candidate.is_file())
}

fn is_link(path: &Path) -> bool {
    fs::symlink_metadata(path)
        .map(|meta| meta.file_type().is_symlink())
        .unwrap_or(false)
}

fn docker_sh(script: &str) -> Result<(), AppError> {
    let output = Command::new("docker")
        .args(["exec", "jellyfin", "sh", "-c", script])
        .output()
        .map_err(|_| AppError::message("No se pudo preparar las series sueltas en Jellyfin"))?;
    if !output.status.success() {
        let detail = String::from_utf8_lossy(&output.stderr);
        return Err(AppError::message(format!(
            "No se pudo preparar las series sueltas: {}",
            detail.trim()
        )));
    }
    Ok(())
}

fn sh_quote(value: &str) -> String {
    format!("'{}'", value.replace('\'', "'\\''"))
}

fn collections_path() -> Result<PathBuf, AppError> {
    Ok(media_paths::jellyfin_dir()?.join(".saga-collections.json"))
}

fn read_collections() -> Result<SagaCollections, AppError> {
    let path = collections_path()?;
    if !path.is_file() {
        return Ok(SagaCollections::default());
    }
    let content = fs::read_to_string(path).map_err(|err| AppError::message(err.to_string()))?;
    serde_json::from_str(&content).map_err(|err| AppError::message(err.to_string()))
}

fn write_collections(value: &SagaCollections) -> Result<(), AppError> {
    let path = collections_path()?;
    let content = serde_json::to_string_pretty(value).map_err(|err| AppError::message(err.to_string()))?;
    fs::write(path, content).map_err(|err| AppError::message(err.to_string()))
}
