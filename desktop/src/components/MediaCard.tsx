import { useState } from "react";
import { Link } from "react-router-dom";
import { Play } from "lucide-react";
import { imageUrl } from "../api";
import { itemTypeLabel, progressRatio } from "../media";
import { releaseLabel } from "../releaseDate";
import type { MediaItem } from "../types";

type MediaCardProps = {
  item: MediaItem;
  to: string;
  artwork?: "own" | "season" | "none";
};

export function MediaCard({ item, to, artwork }: MediaCardProps) {
  const mode = artwork ?? (item.itemType === "Episode" ? "season" : "own");
  const [seasonImageFailed, setSeasonImageFailed] = useState(false);
  const seasonId = item.seasonId ?? "";
  const showSeasonImage = mode === "season" && Boolean(seasonId) && !seasonImageFailed;
  const showOwnImage = mode === "own" && item.hasPrimaryImage;
  const showPlaceholder = mode === "own" && !item.hasPrimaryImage;
  const showImageBlock = showSeasonImage || showOwnImage || showPlaceholder;
  const progress = progressRatio(item);

  return (
    <Link className="media-card" to={to}>
      {showOwnImage && <img src={imageUrl(item.id)} alt={item.name} loading="lazy" />}
      {showSeasonImage && (
        <img
          src={imageUrl(seasonId)}
          alt={item.name}
          loading="lazy"
          onError={() => setSeasonImageFailed(true)}
        />
      )}
      {showPlaceholder && <div className="placeholder">{item.name}</div>}
      {!showImageBlock && <div className="placeholder">{item.name}</div>}
      {progress > 0 && (
        <div className="progress" aria-hidden="true">
          <span style={{ width: `${Math.round(progress * 100)}%` }} />
        </div>
      )}
      <div className="hover-layer">
        <Play size={28} />
      </div>
      <div className="media-card-body">
        <strong>{item.name}</strong>
        <small>
          {[releaseLabel(item), itemTypeLabel(item), item.played ? "Visto" : null]
            .filter(Boolean)
            .join(" · ")}
        </small>
      </div>
    </Link>
  );
}
