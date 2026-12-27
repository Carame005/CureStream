import { FormEvent, useState } from "react";
import { useNavigate } from "react-router-dom";
import { api, errorMessage } from "../api";
import { useAppStore } from "../store";

export function LoginPage() {
  const navigate = useNavigate();
  const setSession = useAppStore((state) => state.setSession);
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const session = await api.login(username, password);
      setSession(session);
      setPassword("");
      navigate("/");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="panel stack">
      <h1 className="section-title">Entrar</h1>
      <p className="lede">Usa el usuario de Jellyfin. La contraseña no se guarda.</p>
      <form className="stack" onSubmit={onSubmit}>
        <label>
          Usuario
          <input value={username} onChange={(event) => setUsername(event.target.value)} />
        </label>
        <label>
          Contraseña
          <input
            type="password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
          />
        </label>
        <button className="primary" disabled={busy} type="submit">
          {busy ? "Entrando..." : "Iniciar sesión"}
        </button>
      </form>
      {error && <div className="status error">{error}</div>}
    </section>
  );
}
