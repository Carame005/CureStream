import { useEffect, useState, type ReactNode } from "react";
import { Navigate, Route, Routes, useLocation, useNavigate, useSearchParams } from "react-router-dom";
import { api } from "./api";
import { AppSidebar } from "./components/AppSidebar";
import { AppTopBar } from "./components/AppTopBar";
import { CatalogPage } from "./pages/CatalogPage";
import { FavoritesPage, HistoryPage, SearchPage } from "./pages/CollectionPages";
import { DetailPage } from "./pages/DetailPage";
import { DiagnosticsPage } from "./pages/DiagnosticsPage";
import { HomePage } from "./pages/HomePage";
import { LoginPage } from "./pages/LoginPage";
import { PlayerPage } from "./pages/PlayerPage";
import { SettingsPage } from "./pages/SettingsPage";
import { SetupPage } from "./pages/SetupPage";
import { useAppStore } from "./store";
import { toggleAppFullscreen } from "./window";

function titleFor(pathname: string): string {
  if (pathname.startsWith("/peliculas")) return "Películas";
  if (pathname.startsWith("/series")) return "Series";
  if (pathname.startsWith("/mi-lista")) return "Mi lista";
  if (pathname.startsWith("/historial")) return "Historial";
  if (pathname.startsWith("/buscar")) return "Buscar";
  if (pathname.startsWith("/diagnostico")) return "Diagnóstico";
  if (pathname.startsWith("/configuracion") || pathname.startsWith("/setup") || pathname.startsWith("/carpetas")) {
    return "Configuración";
  }
  if (pathname.startsWith("/item/")) return "Detalle";
  if (pathname.startsWith("/login")) return "Entrar";
  return "Inicio";
}

function Shell({ children }: { children: ReactNode }) {
  const session = useAppStore((state) => state.session);
  const health = useAppStore((state) => state.health);
  const setSession = useAppStore((state) => state.setSession);
  const navigate = useNavigate();
  const location = useLocation();
  const [collapsed, setCollapsed] = useState(false);
  const [query, setQuery] = useState("");
  const playerMode = location.pathname.startsWith("/play/");

  async function onLogout() {
    await api.logout();
    setSession(null);
    navigate("/login");
  }

  if (playerMode) {
    return <main className="content player-content">{children}</main>;
  }

  return (
    <div className={`app-shell${collapsed ? " collapsed" : ""}`}>
      <AppSidebar
        username={session?.username}
        collapsed={collapsed}
        onToggle={() => setCollapsed((value) => !value)}
        onLogout={() => void onLogout()}
        showSessionActions={Boolean(session)}
      />
      <main className="content">
        <AppTopBar
          title={titleFor(location.pathname)}
          query={query}
          onQuery={setQuery}
          onSearch={() => navigate(`/buscar?q=${encodeURIComponent(query.trim())}`)}
          showTools={Boolean(session)}
        />
        {health && !health.reachable && (
          <div className="status error" style={{ marginBottom: 16 }}>Sin conexión con Jellyfin</div>
        )}
        {children}
      </main>
    </div>
  );
}

function SearchRoute() {
  const [params] = useSearchParams();
  return <SearchPage term={params.get("q") ?? ""} />;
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

  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "F11") {
        event.preventDefault();
        void toggleAppFullscreen();
      }
    }
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, []);

  if (!ready) return <div className="status">Cargando CureStream...</div>;

  return (
    <Routes>
      <Route path="/setup" element={<Shell><SetupPage /></Shell>} />
      <Route
        path="/login"
        element={server ? <Shell><LoginPage /></Shell> : <Navigate to="/setup" replace />}
      />
      <Route
        path="/"
        element={
          !server ? <Navigate to="/setup" replace /> :
          !session ? <Navigate to="/login" replace /> :
          <Shell><HomePage /></Shell>
        }
      />
      <Route path="/peliculas" element={session ? <Shell><CatalogPage kind="movies" /></Shell> : <Navigate to="/login" replace />} />
      <Route path="/series" element={session ? <Shell><CatalogPage kind="series" /></Shell> : <Navigate to="/login" replace />} />
      <Route path="/mi-lista" element={session ? <Shell><FavoritesPage /></Shell> : <Navigate to="/login" replace />} />
      <Route path="/historial" element={session ? <Shell><HistoryPage /></Shell> : <Navigate to="/login" replace />} />
      <Route path="/buscar" element={session ? <Shell><SearchRoute /></Shell> : <Navigate to="/login" replace />} />
      <Route path="/configuracion" element={session ? <Shell><SettingsPage /></Shell> : <Navigate to="/login" replace />} />
      <Route path="/carpetas" element={session ? <Navigate to="/configuracion" replace /> : <Navigate to="/login" replace />} />
      <Route path="/item/:itemId" element={session ? <Shell><DetailPage /></Shell> : <Navigate to="/login" replace />} />
      <Route path="/play/:itemId" element={session ? <Shell><PlayerPage /></Shell> : <Navigate to="/login" replace />} />
      <Route path="/diagnostico" element={session ? <Shell><DiagnosticsPage /></Shell> : <Navigate to="/login" replace />} />
    </Routes>
  );
}
