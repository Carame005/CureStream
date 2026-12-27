import { useState } from "react";
import { Link } from "react-router-dom";
import { imageUrl } from "../api";
import { releaseLabel } from "../releaseDate";
import type { MediaItem } from "../types";

type PosterCardProps = {
  item: MediaItem;
  to: string;
  artwork?: "own" | "season" | "none";
};

export function PosterCard({ item, to, artwork }: PosterCardProps) {
  const mode = artwork ?? (item.itemType === "Episode" ? "season" : "own");
  const [seasonImageFailed, setSeasonImageFailed] = useState(false);
  const seasonId = item.seasonId ?? "";
  const showSeasonImage = mode === "season" && Boolean(seasonId) && !seasonImageFailed;
  const showOwnImage = mode === "own" && item.hasPrimaryImage;
  const showPlaceholder = mode === "own" && !item.hasPrimaryImage;
  const showImageBlock = showSeasonImage || showOwnImage || showPlaceholder;

  return (
    <Link className={`card poster${showImageBlock ? "" : " poster-text"}`} to={to}>
      {showOwnImage && <img src={imageUrl(item.id)} alt={item.name} />}
      {showSeasonImage && (
        <img
          src={imageUrl(seasonId)}
          alt={item.name}
          onError={() => setSeasonImageFailed(true)}
        />
      )}
      {showPlaceholder && <div className="placeholder">{item.name}</div>}
      <div>
        <strong>{item.name}</strong>
        <div>
          <small>
            {releaseLabel(item) ?? item.seriesName ?? (item.itemType === "BoxSet" ? "Saga" : item.itemType)}
            {item.played ? " · Visto" : ""}
          </small>
        </div>
      </div>
    </Link>
  );
}
