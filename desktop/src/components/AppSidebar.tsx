import { NavLink } from "react-router-dom";
import {
  Clock3,
  Film,
  Heart,
  Home,
  LogOut,
  PanelLeftClose,
  PanelLeftOpen,
  Settings,
  Stethoscope,
  Tv,
} from "lucide-react";
import icon from "../assets/iconoApp.png";

const links = [
  { to: "/", label: "Inicio", icon: Home, end: true },
  { to: "/peliculas", label: "Películas", icon: Film },
  { to: "/series", label: "Series", icon: Tv },
  { to: "/mi-lista", label: "Mi lista", icon: Heart },
  { to: "/historial", label: "Historial", icon: Clock3 },
];

const secondary = [
  { to: "/diagnostico", label: "Diagnóstico", icon: Stethoscope },
  { to: "/configuracion", label: "Configuración", icon: Settings },
];

export function AppSidebar({
  username,
  collapsed,
  onToggle,
  onLogout,
  showSessionActions,
}: {
  username?: string;
  collapsed: boolean;
  onToggle: () => void;
  onLogout: () => void;
  showSessionActions: boolean;
}) {
  return (
    <aside className="sidebar">
      <div className="brand">
        <img src={icon} alt="CureStream" />
        <div className="brand-copy">
          <strong>CureStream</strong>
          <span>{username ?? "Sin sesión"}</span>
        </div>
      </div>
      <nav className="nav" aria-label="Principal">
        {links.map((link) => {
          const Icon = link.icon;
          return (
            <NavLink key={link.to} to={link.to} end={link.end} title={link.label}>
              <Icon size={18} aria-hidden="true" />
              <span className="nav-label">{link.label}</span>
            </NavLink>
          );
        })}
        <div className="nav-sep" />
        {secondary.map((link) => {
          const Icon = link.icon;
          return (
            <NavLink key={link.to} to={link.to} title={link.label}>
              <Icon size={18} aria-hidden="true" />
              <span className="nav-label">{link.label}</span>
            </NavLink>
          );
        })}
      </nav>
      <div className="sidebar-footer">
        <button className="nav-btn ghost" type="button" onClick={onToggle} aria-label={collapsed ? "Expandir menú" : "Contraer menú"}>
          {collapsed ? <PanelLeftOpen size={18} /> : <PanelLeftClose size={18} />}
          <span className="nav-label">{collapsed ? "Expandir" : "Contraer"}</span>
        </button>
        {showSessionActions && (
          <button className="ghost" type="button" onClick={onLogout}>
            <LogOut size={16} />
            <span className="nav-label">Cerrar sesión</span>
          </button>
        )}
      </div>
    </aside>
  );
}
