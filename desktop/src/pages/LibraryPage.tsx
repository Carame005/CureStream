import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { api, errorMessage } from "../api";
import { PosterCard } from "../components/PosterCard";
import type { MediaItem } from "../types";

async function seriesCatalog(parentId: string): Promise<MediaItem[]> {
  const [series, boxsets] = await Promise.all([api.getLibraryItems(parentId), api.getBoxSets()]);
  const grouped = new Set<string>();
  const cards: MediaItem[] = [];
  for (const boxset of boxsets) {
    const children = await api.getLibraryItems(boxset.id);
    const members = children.filter((child) => child.itemType === "Series");
    if (members.length === 0) continue;
    cards.push(boxset);
    members.forEach((member) => grouped.add(member.id));
  }
  for (const item of series) {
    if (!grouped.has(item.id)) cards.push(item);
  }
  return cards;
}

export function LibraryPage() {
  const [searchParams] = useSearchParams();
  const wantedType = searchParams.get("tipo");
  const [views, setViews] = useState<MediaItem[]>([]);
  const [selected, setSelected] = useState<string>("");
  const [items, setItems] = useState<MediaItem[]>([]);
  const [latest, setLatest] = useState<MediaItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    async function load() {
      setLoading(true);
      setError("");
      try {
        try {
          await api.getMediaFolders();
          await api.syncSeriesLayout();
        } catch {
          // La organización de sagas solo se aplica en el PC donde está Jellyfin.
        }
        const [nextViews, nextLatest] = await Promise.all([api.getViews(), api.getLatest()]);
        if (cancelled) return;
        const visible = nextViews.filter((view) => view.collectionType !== "boxsets");
        setViews(visible);
        setLatest(nextLatest.filter((item) => item.itemType === "Series"));
        const preferred =
          visible.find((view) =>
            wantedType === "series"
              ? view.collectionType === "tvshows"
              : wantedType === "peliculas"
                ? view.collectionType === "movies"
                : false,
          ) ?? visible[0];
        const first = preferred?.id ?? "";
        setSelected(first);
        if (first) {
          const library =
            preferred?.collectionType === "tvshows"
              ? await seriesCatalog(first)
              : await api.getLibraryItems(first);
          if (!cancelled) setItems(library);
        }
      } catch (err) {
        if (!cancelled) setError(errorMessage(err));
      } finally {
        if (!cancelled) setLoading(false);
      }
    }
    void load();
    return () => {
      cancelled = true;
    };
  }, [wantedType]);

  async function openView(id: string) {
    setSelected(id);
    setLoading(true);
    setError("");
    try {
      const view = views.find((entry) => entry.id === id);
      setItems(view?.collectionType === "tvshows" ? await seriesCatalog(id) : await api.getLibraryItems(id));
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  return (
    <section>
      <h1 className="page-title">Biblioteca</h1>
      <p className="lede">Películas y series disponibles en tu servidor.</p>
      <div className="row" style={{ marginBottom: 20 }}>
        {views.map((view) => (
          <button
            key={view.id}
            className={selected === view.id ? "primary" : "ghost"}
            onClick={() => void openView(view.id)}
            type="button"
          >
            {view.name}
          </button>
        ))}
      </div>
      {loading && <div className="status">Cargando biblioteca...</div>}
      {error && <div className="status error">{error}</div>}
      {!loading && !error && latest.length > 0 && (
        <>
          <h2>Añadido recientemente</h2>
          <div className="grid" style={{ marginBottom: 28 }}>
            {latest.map((item) => (
              <PosterCard key={item.id} item={item} to={`/item/${item.id}`} />
            ))}
          </div>
        </>
      )}
      {!loading && !error && items.length === 0 && (
        <div className="status empty">
          Esta biblioteca está vacía. Añade archivos en las carpetas de medios de Jellyfin y vuelve a escanear.
        </div>
      )}
      <div className="grid">
        {items.map((item) => (
          <PosterCard key={item.id} item={item} to={`/item/${item.id}`} />
        ))}
      </div>
    </section>
  );
}
