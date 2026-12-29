import { useEffect, useState } from "react";
import { api, errorMessage } from "../api";
import { seriesCatalog } from "../catalog";
import { ContinueWatchingCard } from "../components/ContinueWatchingCard";
import { HeroBanner } from "../components/HeroBanner";
import { MediaCard } from "../components/MediaCard";
import { MediaCarousel } from "../components/MediaCarousel";
import { EmptyState, ErrorState, LoadingState } from "../components/States";
import type { MediaItem } from "../types";
import { mergeLastWatched } from "../watchState";

export function HomePage() {
  const [resume, setResume] = useState<MediaItem[]>([]);
  const [latest, setLatest] = useState<MediaItem[]>([]);
  const [series, setSeries] = useState<MediaItem[]>([]);
  const [movies, setMovies] = useState<MediaItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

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
      const views = (await api.getViews()).filter((view) => view.collectionType !== "boxsets");
      const seriesView = views.find((view) => view.collectionType === "tvshows");
      const moviesView = views.find((view) => view.collectionType === "movies");
      const [nextResume, nextLatest, nextSeries, nextMovies] = await Promise.all([
        api.getResume(),
        api.getLatest(),
        seriesView ? seriesCatalog(seriesView.id) : Promise.resolve([]),
        moviesView ? api.getLibraryItems(moviesView.id) : Promise.resolve([]),
      ]);
      setResume(mergeLastWatched(nextResume));
      setLatest(nextLatest);
      setSeries(nextSeries);
      setMovies(nextMovies);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
  }, []);

  if (loading) return <LoadingState label="Cargando inicio..." />;
  if (error) return <ErrorState message={error} onRetry={() => void load()} />;

  const hero = resume[0] ?? latest[0] ?? series[0] ?? movies[0] ?? null;
  const empty = !hero && resume.length === 0 && latest.length === 0 && series.length === 0 && movies.length === 0;

  if (empty) {
    return (
      <EmptyState
        title="La biblioteca está vacía. Añade archivos en las carpetas de medios de Jellyfin y vuelve a escanear."
        actionLabel="Actualizar"
        onAction={() => void load()}
      />
    );
  }

  return (
    <section>
      {hero && <HeroBanner item={hero} />}
      {resume.length > 0 && (
        <MediaCarousel title="Continuar viendo">
          {resume.map((item) => (
            <ContinueWatchingCard key={item.id} item={item} />
          ))}
        </MediaCarousel>
      )}
      {latest.length > 0 && (
        <MediaCarousel title="Añadido recientemente">
          {latest.map((item) => (
            <MediaCard key={item.id} item={item} to={`/item/${item.id}`} />
          ))}
        </MediaCarousel>
      )}
      {series.length > 0 && (
        <MediaCarousel title="Series">
          {series.map((item) => (
            <MediaCard key={item.id} item={item} to={`/item/${item.id}`} />
          ))}
        </MediaCarousel>
      )}
      {movies.length > 0 && (
        <MediaCarousel title="Películas">
          {movies.map((item) => (
            <MediaCard key={item.id} item={item} to={`/item/${item.id}`} />
          ))}
        </MediaCarousel>
      )}
    </section>
  );
}
