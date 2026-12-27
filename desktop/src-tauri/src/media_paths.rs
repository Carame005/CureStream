use crate::error::AppError;
use serde::Serialize;
use std::fs;
use std::path::{Path, PathBuf};
use std::process::Command;
use std::time::Duration;

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct MediaFolders {
    pub movies_path: String,
    pub series_path: String,
}

pub fn jellyfin_dir() -> Result<PathBuf, AppError> {
    if let Ok(explicit) = std::env::var("CURESTREAM_JELLYFIN_DIR") {
        let path = PathBuf::from(explicit);
        if path.join("docker-compose.yml").is_file() {
            return Ok(path);
        }
    }

    let mut starts = Vec::new();
    if let Ok(cwd) = std::env::current_dir() {
        starts.push(cwd);
    }
    if let Ok(exe) = std::env::current_exe() {
        if let Some(parent) = exe.parent() {
            starts.push(parent.to_path_buf());
        }
    }

    for start in starts {
        let mut current = start;
        for _ in 0..8 {
            let candidate = current.join("infra").join("jellyfin");
            if candidate.join("docker-compose.yml").is_file() {
                return Ok(candidate);
            }
            if !current.pop() {
                break;
            }
        }
    }

    Err(AppError::message(
        "No se encontró infra/jellyfin. Arranca la app desde el equipo donde está Jellyfin.",
    ))
}

pub fn read_folders() -> Result<MediaFolders, AppError> {
    let dir = jellyfin_dir()?;
    let values = read_env(&dir.join(".env"))?;
    Ok(MediaFolders {
        movies_path: values
            .get("MOVIES_PATH")
            .cloned()
            .unwrap_or_else(|| "./media/peliculas".into()),
        series_path: values
            .get("SERIES_PATH")
            .cloned()
            .unwrap_or_else(|| "./media/series".into()),
    })
}

pub fn apply_folders(movies_path: &str, series_path: &str) -> Result<MediaFolders, AppError> {
    let movies = normalize_existing_dir(movies_path, "películas")?;
    let series = normalize_existing_dir(series_path, "series")?;
    let dir = jellyfin_dir()?;
    write_env_value(&dir.join(".env"), "MOVIES_PATH", &movies)?;
    write_env_value(&dir.join(".env"), "SERIES_PATH", &series)?;

    let output = Command::new("docker")
        .args(["compose", "up", "-d"])
        .current_dir(&dir)
        .output()
        .map_err(|_| AppError::message("No se pudo ejecutar Docker Compose"))?;
    if !output.status.success() {
        let detail = String::from_utf8_lossy(&output.stderr);
        return Err(AppError::message(format!(
            "Docker no pudo aplicar las carpetas: {}",
            detail.trim()
        )));
    }

    wait_for_health()?;
    read_folders()
}

fn normalize_existing_dir(path: &str, label: &str) -> Result<String, AppError> {
    let trimmed = path.trim();
    if trimmed.is_empty() {
        return Err(AppError::message(format!("Indica la carpeta de {label}")));
    }
    let dir = jellyfin_dir()?;
    let candidate = if Path::new(trimmed).is_absolute() {
        PathBuf::from(trimmed)
    } else {
        dir.join(trimmed)
    };
    if !candidate.is_dir() {
        return Err(AppError::message(format!(
            "La carpeta de {label} no existe: {trimmed}"
        )));
    }
    Ok(trimmed.replace('\\', "/"))
}

fn read_env(path: &Path) -> Result<std::collections::HashMap<String, String>, AppError> {
    let mut values = std::collections::HashMap::new();
    if !path.is_file() {
        return Ok(values);
    }
    let content = fs::read_to_string(path).map_err(|err| AppError::message(err.to_string()))?;
    for line in content.lines() {
        let trimmed = line.trim();
        if trimmed.is_empty() || trimmed.starts_with('#') {
            continue;
        }
        if let Some((key, value)) = trimmed.split_once('=') {
            values.insert(key.trim().to_string(), value.trim().to_string());
        }
    }
    Ok(values)
}

fn write_env_value(path: &Path, key: &str, value: &str) -> Result<(), AppError> {
    let mut lines = if path.is_file() {
        fs::read_to_string(path)
            .map_err(|err| AppError::message(err.to_string()))?
            .lines()
            .map(str::to_string)
            .collect::<Vec<_>>()
    } else {
        Vec::new()
    };
    let mut replaced = false;
    for line in &mut lines {
        if line.starts_with(&format!("{key}=")) {
            *line = format!("{key}={value}");
            replaced = true;
        }
    }
    if !replaced {
        lines.push(format!("{key}={value}"));
    }
    fs::write(path, lines.join("\n") + "\n").map_err(|err| AppError::message(err.to_string()))
}

fn wait_for_health() -> Result<(), AppError> {
    let client = reqwest::blocking::Client::builder()
        .timeout(Duration::from_secs(3))
        .build()
        .map_err(|err| AppError::message(err.to_string()))?;
    for _ in 0..20 {
        if let Ok(response) = client.get("http://127.0.0.1:8096/health").send() {
            if let Ok(body) = response.text() {
                if body.trim() == "Healthy" {
                    return Ok(());
                }
            }
        }
        std::thread::sleep(Duration::from_secs(2));
    }
    Err(AppError::message(
        "Las carpetas se guardaron, pero Jellyfin no llegó a estar sano",
    ))
}
