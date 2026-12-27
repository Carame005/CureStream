import type { MediaItem } from "./types";

export function itemTypeLabel(item: MediaItem): string {
  if (item.itemType === "BoxSet") return "Saga";
  if (item.itemType === "Movie") return "Película";
  if (item.itemType === "Series") return "Serie";
  if (item.itemType === "Season") return "Temporada";
  if (item.itemType === "Episode") return "Episodio";
  return item.itemType;
}

export function durationLabel(ticks?: number | null): string | null {
  if (!ticks || ticks <= 0) return null;
  const totalMinutes = Math.round(ticks / 10_000_000 / 60);
  if (totalMinutes < 60) return `${totalMinutes} min`;
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;
  return minutes ? `${hours} h ${minutes} min` : `${hours} h`;
}

export function progressRatio(item: MediaItem): number {
  if (item.playedPercentage && item.playedPercentage > 0) {
    return Math.min(1, item.playedPercentage / 100);
  }
  if (item.runTimeTicks && item.runTimeTicks > 0 && item.playbackPositionTicks > 0) {
    return Math.min(1, item.playbackPositionTicks / item.runTimeTicks);
  }
  return 0;
}

export function playableId(item: MediaItem): string | null {
  if (item.itemType === "Movie" || item.itemType === "Episode") return item.id;
  return null;
}
