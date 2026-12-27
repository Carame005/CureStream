import { useEffect, useState } from "react";
import { api, errorMessage } from "../api";
import { useAppStore } from "../store";
import type { LogRecord } from "../types";

export function DiagnosticsPage() {
  const health = useAppStore((state) => state.health);
  const setHealth = useAppStore((state) => state.setHealth);
  const [logs, setLogs] = useState<LogRecord[]>([]);
  const [exportPath, setExportPath] = useState("");
  const [error, setError] = useState("");

  async function refresh() {
    setError("");
    try {
      const [nextHealth, nextLogs] = await Promise.all([api.checkHealth(), api.getRecentLogs()]);
      setHealth(nextHealth);
      setLogs(nextLogs);
    } catch (err) {
      setError(errorMessage(err));
    }
  }

  useEffect(() => {
    void refresh();
  }, []);

  async function exportLogs() {
    try {
      setExportPath(await api.exportDiagnostics());
    } catch (err) {
      setError(errorMessage(err));
    }
  }

  return (
    <section className="stack">
      <h1 className="page-title">Diagnóstico</h1>
      <p className="lede">Estado del servidor y últimos eventos, sin secretos.</p>
      <div className={health?.reachable ? "status" : "status error"}>
        {health?.message ?? "Todavía no hay comprobación"}
        {health?.version ? ` · Jellyfin ${health.version}` : ""}
      </div>
      <div className="row">
        <button className="primary" type="button" onClick={() => void refresh()}>
          Reintentar conexión
        </button>
        <button className="ghost" type="button" onClick={() => void exportLogs()}>
          Exportar diagnóstico
        </button>
      </div>
      {exportPath && <div className="status">Paquete creado en {exportPath}</div>}
      {error && <div className="status error">{error}</div>}
      <div className="panel" style={{ maxWidth: "100%" }}>
        {logs.length === 0 ? (
          <div className="status empty">No hay logs recientes.</div>
        ) : (
          logs.map((log, index) => (
            <p key={`${log.timestamp}-${index}`}>
              <strong>{log.level}</strong> {log.timestamp} — {log.message}
            </p>
          ))
        )}
      </div>
    </section>
  );
}
