use chrono::Utc;
use serde_json::{json, Value};
use std::fs::{self, OpenOptions};
use std::io::Write;
use std::path::{Path, PathBuf};
use std::sync::Mutex;
use uuid::Uuid;

const MAX_LOG_BYTES: u64 = 50 * 1024 * 1024;

pub struct AppLogger {
    dir: PathBuf,
    session_id: String,
    lock: Mutex<()>,
}

impl AppLogger {
    pub fn new(dir: PathBuf) -> Self {
        let _ = fs::create_dir_all(&dir);
        Self {
            dir,
            session_id: format!("sess_{}", Uuid::new_v4().simple()),
            lock: Mutex::new(()),
        }
    }

    pub fn dir(&self) -> &Path {
        &self.dir
    }

    pub fn session_id(&self) -> &str {
        &self.session_id
    }

    pub fn log(
        &self,
        level: &str,
        component: &str,
        operation_id: &str,
        correlation_id: &str,
        message: &str,
        details: Value,
        duration_ms: Option<u128>,
        result: &str,
        error: Option<Value>,
    ) {
        let mut record = json!({
            "timestamp": Utc::now().to_rfc3339_opts(chrono::SecondsFormat::Millis, true),
            "level": level,
            "component": component,
            "version": env!("CARGO_PKG_VERSION"),
            "sessionId": self.session_id,
            "operationId": operation_id,
            "correlationId": correlation_id,
            "message": message,
            "details": details,
            "result": result,
        });
        if let Some(duration) = duration_ms {
            record["durationMs"] = json!(duration);
        }
        if let Some(err) = error {
            record["error"] = err;
        }

        let _guard = self.lock.lock().ok();
        let path = self.dir.join("curestream.log");
        if let Ok(meta) = fs::metadata(&path) {
            if meta.len() > MAX_LOG_BYTES {
                let rotated = self.dir.join(format!(
                    "curestream-{}.log",
                    Utc::now().format("%Y%m%d%H%M%S")
                ));
                let _ = fs::rename(&path, rotated);
            }
        }
        if let Ok(mut file) = OpenOptions::new().create(true).append(true).open(&path) {
            let _ = writeln!(file, "{record}");
        }
    }

    pub fn recent(&self, limit: usize) -> Vec<Value> {
        let path = self.dir.join("curestream.log");
        let Ok(content) = fs::read_to_string(path) else {
            return Vec::new();
        };
        content
            .lines()
            .rev()
            .take(limit)
            .filter_map(|line| serde_json::from_str(line).ok())
            .collect()
    }
}

pub fn mask_secret(value: &str) -> String {
    if value.len() <= 4 {
        "****".into()
    } else {
        format!("****{}", &value[value.len() - 4..])
    }
}
