use serde::Serialize;

#[derive(Debug, thiserror::Error)]
pub enum AppError {
    #[error("{0}")]
    Message(String),
    #[error("No hay una sesión activa")]
    NotAuthenticated,
    #[error("El servidor no está configurado")]
    ServerNotConfigured,
    #[error("No se pudo conectar con Jellyfin")]
    Unreachable,
    #[error("Usuario o contraseña incorrectos")]
    InvalidCredentials,
    #[error("La sesión ha caducado")]
    Unauthorized,
}

impl AppError {
    pub fn message(msg: impl Into<String>) -> Self {
        Self::Message(msg.into())
    }
}

impl Serialize for AppError {
    fn serialize<S>(&self, serializer: S) -> Result<S::Ok, S::Error>
    where
        S: serde::Serializer,
    {
        serializer.serialize_str(&self.to_string())
    }
}

impl From<reqwest::Error> for AppError {
    fn from(value: reqwest::Error) -> Self {
        if value.is_connect() || value.is_timeout() {
            AppError::Unreachable
        } else {
            AppError::Message("Error de red al hablar con Jellyfin".into())
        }
    }
}
