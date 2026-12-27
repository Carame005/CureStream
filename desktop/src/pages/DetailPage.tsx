import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { api, errorMessage, imageUrl } from "../api";
import { PosterCard } from "../components/PosterCard";
import { releaseLabel } from "../releaseDate";
import type { MediaItem } from "../types";

function Cover({ item }: { item: MediaItem }) {
  if (item.itemType === "Episode") {
    return null;
  }
  if (item.hasPrimaryImage) {
    return <img className="detail-cover" src={imageUrl(item.id)} alt={item.name} />;
  }
  return <div className="detail-cover placeholder">{item.name}</div>;
}

export function DetailPage() {
  const { itemId = "" } = useParams();
  const [item, setItem] = useState<MediaItem | null>(null);
  const [season, setSeason] = useState<MediaItem | null>(null);
  const [seasons, setSeasons] = useState<MediaItem[]>([]);
  const [episodes, setEpisodes] = useState<MediaItem[]>([]);
  const [seriesInSaga, setSeriesInSaga] = useState<MediaItem[]>([]);
  const [backLink, setBackLink] = useState<{ to: string; label: string } | null>(null);
  const [seasonImageFailed, setSeasonImageFailed] = useState(false);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    async function load() {
      setLoading(true);
      setError("");
      setSeason(null);
      setSeasons([]);
      setEpisodes([]);
      setSeriesInSaga([]);
      setBackLink(null);
      setSeasonImageFailed(false);
      try {
        const detail = await api.getItem(itemId);
        if (cancelled) return;
        setItem(detail);
        if (detail.itemType === "BoxSet" || detail.itemType === "Movie") {
          if (!cancelled) {
            setBackLink({
              to: detail.itemType === "Movie" ? "/?tipo=peliculas" : "/?tipo=series",
              label: "Volver a la biblioteca",
            });
          }
        }
        if (detail.itemType === "BoxSet") {
          const children = await api.getLibraryItems(detail.id);
          if (!cancelled) setSeriesInSaga(children.filter((child) => child.itemType === "Series"));
        }
        if (detail.itemType === "Series") {
          const [nextSeasons, boxsets] = await Promise.all([api.getSeasons(detail.id), api.getBoxSets()]);
          if (cancelled) return;
          setSeasons(nextSeasons);
          let saga: MediaItem | undefined;
          for (const boxset of boxsets) {
            const children = await api.getLibraryItems(boxset.id);
            if (children.some((child) => child.id === detail.id)) {
              saga = boxset;
              break;
            }
          }
          if (!cancelled) {
            setBackLink(
              saga
                ? { to: `/item/${saga.id}`, label: "Volver a la saga" }
                : { to: "/?tipo=series", label: "Volver a la biblioteca" },
            );
          }
        }
        if (detail.itemType === "Season") {
          if (!detail.seriesId) {
            throw new Error("La temporada no está asociada a una serie");
          }
          setEpisodes(await api.getEpisodes(detail.seriesId, detail.id));
        }
        if (detail.itemType === "Episode" && detail.seasonId) {
          setSeason(await api.getItem(detail.seasonId));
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
  }, [itemId]);

  if (loading) return <div className="status">Cargando ficha...</div>;
  if (error) return <div className="status error">{error}</div>;
  if (!item) return <div className="status empty">No se encontró el título.</div>;

  const playable = item.itemType === "Movie" || item.itemType === "Episode";
  const resume = item.playbackPositionTicks > 0;
  const episodeCover = item.itemType === "Episode" && season?.hasPrimaryImage && !seasonImageFailed;

  return (
    <section className="stack">
      <div className="row">
        {item.itemType !== "Episode" && <Cover item={item} />}
        {episodeCover && season && (
          <img
            className="detail-cover"
            src={imageUrl(season.id)}
            alt={item.name}
            onError={() => setSeasonImageFailed(true)}
          />
        )}
        <div className="stack">
          <h1 className="page-title">{item.name}</h1>
          <p className="lede">
            {[
              item.itemType === "BoxSet" ? "Saga" : releaseLabel(item),
              item.seriesName,
              item.played ? "Visto" : null,
            ]
              .filter(Boolean)
              .join(" · ") || item.itemType}
          </p>
          {item.itemType !== "BoxSet" && <p>{item.overview || "Sin sinopsis."}</p>}
          {playable && (
            <Link className="primary" to={`/play/${item.id}`} style={{ width: "fit-content", borderRadius: 14, padding: "10px 16px", color: "white" }}>
              {resume ? "Continuar" : "Reproducir"}
            </Link>
          )}
          {backLink && (
            <Link className="ghost" to={backLink.to} style={{ width: "fit-content", borderRadius: 14, padding: "10px 16px" }}>
              {backLink.label}
            </Link>
          )}
          {item.itemType === "Season" && item.seriesId && (
            <Link className="ghost" to={`/item/${item.seriesId}`} style={{ width: "fit-content", borderRadius: 14, padding: "10px 16px" }}>
              Volver a la serie
            </Link>
          )}
          {item.itemType === "Episode" && item.seasonId && (
            <Link className="ghost" to={`/item/${item.seasonId}`} style={{ width: "fit-content", borderRadius: 14, padding: "10px 16px" }}>
              Volver a la temporada
            </Link>
          )}
        </div>
      </div>

      {item.itemType === "BoxSet" && (
        seriesInSaga.length === 0 ? (
          <div className="status empty">Esta saga no tiene series.</div>
        ) : (
          <div className="grid">
            {seriesInSaga.map((entry) => (
              <PosterCard key={entry.id} item={entry} to={`/item/${entry.id}`} artwork="own" />
            ))}
          </div>
        )
      )}

      {item.itemType === "Series" && (
        seasons.length === 0 ? (
          <div className="status empty">Esta serie no tiene temporadas.</div>
        ) : (
          <div className="grid">
            {seasons.map((entry) => (
              <PosterCard key={entry.id} item={entry} to={`/item/${entry.id}`} artwork="own" />
            ))}
          </div>
        )
      )}

      {item.itemType === "Season" && (
        episodes.length === 0 ? (
          <div className="status empty">Esta temporada no tiene episodios.</div>
        ) : (
          <div className="episode-list">
            {episodes.map((episode) => (
              <PosterCard
                key={episode.id}
                item={{ ...episode, seasonId: episode.seasonId ?? item.id }}
                to={`/item/${episode.id}`}
                artwork={item.hasPrimaryImage ? "season" : "none"}
              />
            ))}
          </div>
        )
      )}
    </section>
  );
}
