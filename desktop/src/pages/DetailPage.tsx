import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { api, backdropUrl, errorMessage, imageUrl } from "../api";
import { EpisodeCard } from "../components/EpisodeCard";
import { MediaCard } from "../components/MediaCard";
import { EmptyState, ErrorState, LoadingState } from "../components/States";
import { durationLabel } from "../media";
import { releaseLabel } from "../releaseDate";
import type { MediaItem } from "../types";

function Cover({ item }: { item: MediaItem }) {
  if (item.itemType === "Episode") return null;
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
  const [selectedSeasonId, setSelectedSeasonId] = useState("");
  const [episodes, setEpisodes] = useState<MediaItem[]>([]);
  const [seriesInSaga, setSeriesInSaga] = useState<MediaItem[]>([]);
  const [backLink, setBackLink] = useState<{ to: string; label: string } | null>(null);
  const [seasonImageFailed, setSeasonImageFailed] = useState(false);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [favoriteBusy, setFavoriteBusy] = useState(false);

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
      setItem(detail);
      if (detail.itemType === "BoxSet" || detail.itemType === "Movie") {
        setBackLink({
          to: detail.itemType === "Movie" ? "/peliculas" : "/series",
          label: "Volver a la biblioteca",
        });
      }
      if (detail.itemType === "BoxSet") {
        const children = await api.getLibraryItems(detail.id);
        setSeriesInSaga(children.filter((child) => child.itemType === "Series"));
      }
      if (detail.itemType === "Series") {
        const [nextSeasons, boxsets] = await Promise.all([api.getSeasons(detail.id), api.getBoxSets()]);
        setSeasons(nextSeasons);
        const firstSeason = nextSeasons[0];
        if (firstSeason) {
          setSelectedSeasonId(firstSeason.id);
          setEpisodes(await api.getEpisodes(detail.id, firstSeason.id));
        }
        let saga: MediaItem | undefined;
        for (const boxset of boxsets) {
          const children = await api.getLibraryItems(boxset.id);
          if (children.some((child) => child.id === detail.id)) {
            saga = boxset;
            break;
          }
        }
        setBackLink(
          saga
            ? { to: `/item/${saga.id}`, label: "Volver a la saga" }
            : { to: "/series", label: "Volver a la biblioteca" },
        );
      }
      if (detail.itemType === "Season") {
        if (!detail.seriesId) throw new Error("La temporada no está asociada a una serie");
        setSelectedSeasonId(detail.id);
        setEpisodes(await api.getEpisodes(detail.seriesId, detail.id));
      }
      if (detail.itemType === "Episode" && detail.seasonId) {
        setSeason(await api.getItem(detail.seasonId));
      }
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
  }, [itemId]);

  async function selectSeason(seasonId: string) {
    if (!item || item.itemType !== "Series") return;
    setSelectedSeasonId(seasonId);
    setEpisodes(await api.getEpisodes(item.id, seasonId));
  }

  async function toggleFavorite() {
    if (!item) return;
    setFavoriteBusy(true);
    try {
      await api.setFavorite(item.id, !item.isFavorite);
      setItem({ ...item, isFavorite: !item.isFavorite });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setFavoriteBusy(false);
    }
  }

  if (loading) return <LoadingState label="Cargando ficha..." />;
  if (error) return <ErrorState message={error} onRetry={() => void load()} />;
  if (!item) return <EmptyState title="No se encontró el título." />;

  const playable = item.itemType === "Movie" || item.itemType === "Episode";
  const resume = item.playbackPositionTicks > 0;
  const episodeCover = item.itemType === "Episode" && season?.hasPrimaryImage && !seasonImageFailed;
  const backdropId = item.backdropItemId;
  const meta = [
    item.itemType === "BoxSet" ? "Saga" : releaseLabel(item),
    durationLabel(item.runTimeTicks),
    item.officialRating,
    item.seriesName,
    item.played ? "Visto" : null,
    item.genres.length > 0 ? item.genres.join(", ") : null,
  ].filter(Boolean);

  return (
    <section className="stack">
      {backdropId && (
        <div className="detail-hero">
          <img className="hero-bg" src={backdropUrl(backdropId)} alt="" />
        </div>
      )}
      <div className="detail-layout">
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
          <p className="lede">{meta.join(" · ") || item.itemType}</p>
          {item.itemType !== "BoxSet" && <p>{item.overview || "Sin sinopsis."}</p>}
          <div className="row">
            {playable && (
              <Link className="primary" to={`/play/${item.id}`}>
                {resume ? "Continuar" : "Reproducir"}
              </Link>
            )}
            <button className="ghost" type="button" disabled={favoriteBusy} onClick={() => void toggleFavorite()}>
              {item.isFavorite ? "Quitar de Mi lista" : "Añadir a Mi lista"}
            </button>
            {backLink && (
              <Link className="ghost" to={backLink.to}>{backLink.label}</Link>
            )}
            {item.itemType === "Season" && item.seriesId && (
              <Link className="ghost" to={`/item/${item.seriesId}`}>Volver a la serie</Link>
            )}
            {item.itemType === "Episode" && item.seasonId && (
              <Link className="ghost" to={`/item/${item.seasonId}`}>Volver a la temporada</Link>
            )}
          </div>
        </div>
      </div>

      {item.itemType === "BoxSet" && (
        seriesInSaga.length === 0 ? (
          <EmptyState title="Esta saga no tiene series." />
        ) : (
          <div className="grid">
            {seriesInSaga.map((entry) => (
              <MediaCard key={entry.id} item={entry} to={`/item/${entry.id}`} artwork="own" />
            ))}
          </div>
        )
      )}

      {item.itemType === "Series" && (
        seasons.length === 0 ? (
          <EmptyState title="Esta serie no tiene temporadas." />
        ) : (
          <>
            <div className="season-tabs">
              {seasons.map((entry) => (
                <button
                  key={entry.id}
                  className={selectedSeasonId === entry.id ? "ghost active" : "ghost"}
                  type="button"
                  onClick={() => void selectSeason(entry.id)}
                >
                  {entry.name}
                </button>
              ))}
            </div>
            <div className="episode-list">
              {episodes.map((episode) => (
                <EpisodeCard
                  key={episode.id}
                  episode={{ ...episode, seasonId: episode.seasonId ?? selectedSeasonId }}
                  seasonHasImage={seasons.find((entry) => entry.id === selectedSeasonId)?.hasPrimaryImage ?? false}
                />
              ))}
            </div>
          </>
        )
      )}

      {item.itemType === "Season" && (
        episodes.length === 0 ? (
          <EmptyState title="Esta temporada no tiene episodios." />
        ) : (
          <div className="episode-list">
            {episodes.map((episode) => (
              <EpisodeCard
                key={episode.id}
                episode={{ ...episode, seasonId: episode.seasonId ?? item.id }}
                seasonHasImage={item.hasPrimaryImage}
              />
            ))}
          </div>
        )
      )}
    </section>
  );
}
