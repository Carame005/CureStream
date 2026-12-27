import { useEffect, type ReactNode } from "react";
import { Navigate, NavLink, Route, Routes, useNavigate } from "react-router-dom";
import { api } from "./api";
import icon from "./assets/iconoApp.png";
import { DetailPage } from "./pages/DetailPage";
import { DiagnosticsPage } from "./pages/DiagnosticsPage";
import { FoldersPage } from "./pages/FoldersPage";
import { LibraryPage } from "./pages/LibraryPage";
import { LoginPage } from "./pages/LoginPage";
import { PlayerPage } from "./pages/PlayerPage";
import { SetupPage } from "./pages/SetupPage";
import { useAppStore } from "./store";

function Shell({ children }: { children: ReactNode }) {
  const session = useAppStore((state) => state.session);
  const health = useAppStore((state) => state.health);
  const setSession = useAppStore((state) => state.setSession);
  const navigate = useNavigate();

  async function onLogout() {
    await api.logout();
    setSession(null);
    navigate("/login");
  }

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <img src={icon} alt="CureStream" />
          <div>
            <strong>CureStream</strong>
            <span>{session?.username ?? "Sin sesión"}</span>
          </div>
        </div>
        <nav className="nav">
          <NavLink to="/" end>Biblioteca</NavLink>
          <NavLink to="/diagnostico">Diagnóstico</NavLink>
          <NavLink to="/setup">Servidor</NavLink>
          <NavLink to="/carpetas">Carpetas</NavLink>
        </nav>
        {health && !health.reachable && (
          <div className="status error">Sin conexión con Jellyfin</div>
        )}
        {session && (
          <button className="ghost" type="button" onClick={() => void onLogout()}>
            Cerrar sesión
          </button>
        )}
      </aside>
      <main className="content">{children}</main>
    </div>
  );
}

export default function App() {
  const ready = useAppStore((state) => state.ready);
  const server = useAppStore((state) => state.server);
  const session = useAppStore((state) => state.session);
  const setReady = useAppStore((state) => state.setReady);
  const setServer = useAppStore((state) => state.setServer);
  const setSession = useAppStore((state) => state.setSession);
  const setHealth = useAppStore((state) => state.setHealth);

  useEffect(() => {
    async function boot() {
      try {
        const [savedServer, savedSession] = await Promise.all([
          api.getSavedServer(),
          api.getSession(),
        ]);
        setServer(savedServer);
        setSession(savedSession);
        if (savedServer) {
          setHealth(await api.checkHealth());
        }
      } finally {
        setReady(true);
      }
    }
    void boot();
  }, [setHealth, setReady, setServer, setSession]);

  if (!ready) return <div className="status">Cargando CureStream...</div>;

  return (
    <Routes>
      <Route path="/setup" element={<Shell><SetupPage /></Shell>} />
      <Route
        path="/carpetas"
        element={session ? <Shell><FoldersPage /></Shell> : <Navigate to="/login" replace />}
      />
      <Route
        path="/login"
        element={server ? <Shell><LoginPage /></Shell> : <Navigate to="/setup" replace />}
      />
      <Route
        path="/"
        element={
          !server ? <Navigate to="/setup" replace /> :
          !session ? <Navigate to="/login" replace /> :
          <Shell><LibraryPage /></Shell>
        }
      />
      <Route
        path="/item/:itemId"
        element={session ? <Shell><DetailPage /></Shell> : <Navigate to="/login" replace />}
      />
      <Route
        path="/play/:itemId"
        element={session ? <Shell><PlayerPage /></Shell> : <Navigate to="/login" replace />}
      />
      <Route
        path="/diagnostico"
        element={session ? <Shell><DiagnosticsPage /></Shell> : <Navigate to="/login" replace />}
      />
    </Routes>
  );
}
