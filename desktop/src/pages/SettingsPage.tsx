import { Link } from "react-router-dom";
import { ThemeSelector } from "../theme";
import { FoldersPage } from "./FoldersPage";
import { SetupPage } from "./SetupPage";

export function SettingsPage() {
  return (
    <section className="stack">
      <div className="panel stack" style={{ maxWidth: 720 }}>
        <h2 className="section-title">Apariencia</h2>
        <ThemeSelector />
      </div>
      <SetupPage embedded />
      <FoldersPage />
      <div className="row">
        <Link className="ghost" to="/diagnostico">Diagnóstico</Link>
        <Link className="ghost" to="/historial">Historial</Link>
      </div>
    </section>
  );
}
