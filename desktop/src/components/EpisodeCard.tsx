import { Link } from "react-router-dom";
import { imageUrl } from "../api";
import { durationLabel, progressRatio } from "../media";
import type { MediaItem } from "../types";

export function EpisodeCard({
  episode,
  seasonHasImage,
}: {
  episode: MediaItem;
  seasonHasImage: boolean;
}) {
  const progress = progressRatio(episode);
  return (
    <Link className="episode-card" to={`/item/${episode.id}`}>
      {seasonHasImage && episode.seasonId ? (
        <img src={imageUrl(episode.seasonId)} alt="" loading="lazy" />
      ) : (
        <div className="placeholder">{episode.indexNumber ?? ""}</div>
      )}
      <div>
        <strong>
          {episode.indexNumber ? `${episode.indexNumber}. ` : ""}
          {episode.name}
        </strong>
        <div className="muted">
          {[durationLabel(episode.runTimeTicks), episode.played ? "Visto" : null]
            .filter(Boolean)
            .join(" · ")}
        </div>
        {progress > 0 && (
          <div className="progress" style={{ marginTop: 8 }}>
            <span style={{ width: `${Math.round(progress * 100)}%` }} />
          </div>
        )}
      </div>
      <span className="ghost">Ver</span>
    </Link>
  );
}
