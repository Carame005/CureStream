import { UserRound } from "lucide-react";
import { Link } from "react-router-dom";
import { ThemeSelector } from "../theme";
import { SearchBar } from "./SearchBar";

export function AppTopBar({
  title,
  query,
  onQuery,
  onSearch,
  showTools,
}: {
  title: string;
  query: string;
  onQuery: (value: string) => void;
  onSearch: () => void;
  showTools: boolean;
}) {
  return (
    <header className="topbar">
      <h1>{title}</h1>
      {showTools && (
        <>
          <SearchBar value={query} onChange={onQuery} onSubmit={onSearch} />
          <ThemeSelector />
          <Link className="icon-btn" to="/configuracion" aria-label="Perfil y configuración">
            <UserRound size={18} />
          </Link>
        </>
      )}
    </header>
  );
}
