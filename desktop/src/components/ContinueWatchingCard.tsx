import { Link } from "react-router-dom";
import { backdropUrl, imageUrl } from "../api";
import { progressRatio } from "../media";
import type { MediaItem } from "../types";

export function ContinueWatchingCard({ item }: { item: MediaItem }) {
  const progress = progressRatio(item);
  const artId = item.backdropItemId ?? item.id;
  const src = item.hasBackdropImage ? backdropUrl(artId) : item.hasPrimaryImage ? imageUrl(item.id) : "";
  return (
    <Link className="media-card continue-card" to={`/play/${item.id}`}>
      {src ? <img src={src} alt={item.name} loading="lazy" /> : <div className="placeholder">{item.name}</div>}
      {progress > 0 && (
        <div className="progress">
          <span style={{ width: `${Math.round(progress * 100)}%` }} />
        </div>
      )}
      <div className="media-card-body">
        <strong>{item.name}</strong>
        <small>{item.seriesName ?? "Continuar"}</small>
      </div>
    </Link>
  );
}
