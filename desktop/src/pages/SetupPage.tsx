import { FormEvent, useState } from "react";
import { useNavigate } from "react-router-dom";
import { api, errorMessage } from "../api";
import { useAppStore } from "../store";

export function SetupPage({ embedded = false }: { embedded?: boolean }) {
  const navigate = useNavigate();
  const setServer = useAppStore((state) => state.setServer);
  const [host, setHost] = useState("192.168.68.66");
  const [port, setPort] = useState("8096");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError("");
    setMessage("");
    try {
      const portNumber = Number(port);
      const health = await api.testConnection(host, portNumber);
      if (!health.reachable) {
        setError(health.message);
        return;
      }
      const info = await api.saveServer(host, portNumber);
      setServer({ host, port: portNumber });
      setMessage(`Conectado a ${info.serverName ?? "Jellyfin"} ${info.version ?? ""}`.trim());
      if (!embedded) navigate("/login");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="panel stack">
      <h1 className={embedded ? "section-title" : "page-title"}>Servidor</h1>
      <p className="lede">Indica la IP y el puerto de Jellyfin en tu red local.</p>
      <form className="stack" onSubmit={onSubmit}>
        <label>
          IP o nombre
          <input value={host} onChange={(event) => setHost(event.target.value)} />
        </label>
        <label>
          Puerto
          <input value={port} onChange={(event) => setPort(event.target.value)} />
        </label>
        <button className="primary" disabled={busy} type="submit">
          {busy ? "Comprobando..." : "Guardar y continuar"}
        </button>
      </form>
      {message && <div className="status">{message}</div>}
      {error && <div className="status error">{error}</div>}
    </section>
  );
}
