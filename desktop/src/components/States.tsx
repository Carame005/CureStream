export function LoadingState({ label = "Cargando..." }: { label?: string }) {
  return (
    <div className="stack" aria-live="polite">
      <div className="skeleton skeleton-hero" />
      <div className="grid">
        <div className="skeleton skeleton-card" />
        <div className="skeleton skeleton-card" />
        <div className="skeleton skeleton-card" />
        <div className="skeleton skeleton-card" />
      </div>
      <div className="status">{label}</div>
    </div>
  );
}

export function EmptyState({
  title,
  actionLabel,
  onAction,
}: {
  title: string;
  actionLabel?: string;
  onAction?: () => void;
}) {
  return (
    <div className="status empty stack">
      <strong>Nada que mostrar</strong>
      <p className="lede" style={{ margin: 0 }}>{title}</p>
      {actionLabel && onAction && (
        <button className="ghost" type="button" onClick={onAction}>
          {actionLabel}
        </button>
      )}
    </div>
  );
}

export function ErrorState({
  message,
  onRetry,
}: {
  message: string;
  onRetry?: () => void;
}) {
  const connection = /conectar|conexi[oó]n|jellyfin|servidor/i.test(message);
  return (
    <div className="status error stack">
      <strong>{connection ? "Sin conexión" : "No se pudo cargar el contenido"}</strong>
      <span>{message}</span>
      {onRetry && (
        <button className="ghost" type="button" onClick={onRetry}>
          Reintentar
        </button>
      )}
    </div>
  );
}
