import { useEffect, useMemo, useState } from "react";
import { api, errorMessage } from "../api";
import { applyCatalogFilters, seriesCatalog, uniqueGenres, uniqueYears } from "../catalog";
import { FilterBar } from "../components/FilterBar";
import { MediaGrid } from "../components/MediaGrid";
import { SearchBar } from "../components/SearchBar";
import { EmptyState, ErrorState, LoadingState } from "../components/States";
import type { MediaItem } from "../types";

export function CatalogPage({ kind }: { kind: "movies" | "series" }) {
  const [items, setItems] = useState<MediaItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [query, setQuery] = useState("");
  const [genre, setGenre] = useState("");
  const [year, setYear] = useState("");
  const [sort, setSort] = useState("name");

  async function load() {
    setLoading(true);
    setError("");
    try {
      if (kind === "series") {
        try {
          await api.syncSeriesLayout();
        } catch {
          // Solo aplica en el PC de Jellyfin.
        }
      }
      const views = await api.getViews();
      const view = views.find((entry) =>
        kind === "series" ? entry.collectionType === "tvshows" : entry.collectionType === "movies",
      );
      if (!view) {
        setItems([]);
        return;
      }
      setItems(kind === "series" ? await seriesCatalog(view.id) : await api.getLibraryItems(view.id));
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
  }, [kind]);

  const filtered = useMemo(
    () => applyCatalogFilters(items, { query, genre, year, sort }),
    [items, query, genre, year, sort],
  );

  if (loading) return <LoadingState label="Cargando catálogo..." />;
  if (error) return <ErrorState message={error} onRetry={() => void load()} />;

  return (
    <section>
      <div className="row" style={{ marginBottom: 16 }}>
        <SearchBar value={query} onChange={setQuery} placeholder="Filtrar en esta biblioteca" />
      </div>
      <FilterBar
        genres={uniqueGenres(items)}
        years={uniqueYears(items)}
        genre={genre}
        year={year}
        sort={sort}
        onGenre={setGenre}
        onYear={setYear}
        onSort={setSort}
      />
      {filtered.length === 0 ? (
        <EmptyState
          title={items.length === 0 ? "Esta biblioteca está vacía." : "No hay títulos con esos filtros."}
          actionLabel="Actualizar"
          onAction={() => void load()}
        />
      ) : (
        <MediaGrid items={filtered} />
      )}
    </section>
  );
}
