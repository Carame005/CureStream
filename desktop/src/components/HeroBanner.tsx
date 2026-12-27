import { Link } from "react-router-dom";
import { backdropUrl, imageUrl } from "../api";
import { durationLabel, playableId } from "../media";
import type { MediaItem } from "../types";

export function HeroBanner({ item }: { item: MediaItem }) {
  const playId = playableId(item);
  const artId = item.backdropItemId ?? item.id;
  const src = item.hasBackdropImage
    ? backdropUrl(artId)
    : item.hasPrimaryImage
      ? imageUrl(item.id)
      : "";
  const meta = [item.year, item.officialRating, durationLabel(item.runTimeTicks)].filter(Boolean);

  return (
    <section className="hero">
      {src ? <img className="hero-bg" src={src} alt="" /> : <div className="placeholder">{item.name}</div>}
      <div className="hero-body">
        <h2 className="page-title" style={{ color: "white" }}>{item.name}</h2>
        {meta.length > 0 && <div className="hero-meta">{meta.join(" · ")}</div>}
        {item.overview && <p>{item.overview}</p>}
        <div className="row">
          {playId && (
            <Link className="primary" to={`/play/${playId}`}>
              Reproducir
            </Link>
          )}
          <Link className="ghost" to={`/item/${item.id}`}>
            Más información
          </Link>
        </div>
      </div>
    </section>
  );
}
