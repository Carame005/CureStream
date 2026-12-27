import { useEffect, useState } from "react";
import { api, errorMessage } from "../api";
import { MediaGrid } from "../components/MediaGrid";
import { EmptyState, ErrorState, LoadingState } from "../components/States";
import type { MediaItem } from "../types";

export function FavoritesPage() {
  return <RemoteGrid loader={() => api.getFavorites()} empty="Todavía no hay títulos en Mi lista." loadingLabel="Cargando Mi lista..." />;
}

export function HistoryPage() {
  return <RemoteGrid loader={() => api.getHistory()} empty="Todavía no hay historial de reproducción." loadingLabel="Cargando historial..." />;
}

export function SearchPage({ term }: { term: string }) {
  return (
    <RemoteGrid
      key={term}
      loader={() => api.searchItems(term)}
      empty={term.trim() ? "No hay resultados para esa búsqueda." : "Escribe un título para buscar."}
      loadingLabel="Buscando..."
    />
  );
}

function RemoteGrid({
  loader,
  empty,
  loadingLabel,
}: {
  loader: () => Promise<MediaItem[]>;
  empty: string;
  loadingLabel: string;
}) {
  const [items, setItems] = useState<MediaItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  async function load() {
    setLoading(true);
    setError("");
    try {
      setItems(await loader());
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
  }, []);

  if (loading) return <LoadingState label={loadingLabel} />;
  if (error) return <ErrorState message={error} onRetry={() => void load()} />;
  if (items.length === 0) {
    return <EmptyState title={empty} actionLabel="Actualizar" onAction={() => void load()} />;
  }
  return <MediaGrid items={items} />;
}
