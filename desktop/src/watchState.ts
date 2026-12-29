import type { MediaItem } from "./types";

const STORAGE_KEY = "curestream.lastWatched";

type StoredLastWatched = {
  item: MediaItem;
  positionTicks: number;
};

export function saveLastWatched(item: MediaItem | null | undefined, positionTicks: number): void {
  if (!item) return;
  if (item.itemType !== "Movie" && item.itemType !== "Episode") return;
  try {
    const payload: StoredLastWatched = {
      item: {
        ...item,
        playbackPositionTicks: positionTicks,
        played: false,
        playedPercentage: null,
      },
      positionTicks,
    };
    localStorage.setItem(STORAGE_KEY, JSON.stringify(payload));
  } catch {
    // Si el almacenamiento local no está disponible, seguimos sin persistir.
  }
}

export function loadLastWatched(): StoredLastWatched | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as StoredLastWatched;
    if (!parsed?.item?.id) return null;
    return parsed;
  } catch {
    return null;
  }
}

export function mergeLastWatched(resume: MediaItem[]): MediaItem[] {
  const last = loadLastWatched();
  if (!last) return resume;
  const item: MediaItem = {
    ...last.item,
    playbackPositionTicks: last.positionTicks,
    played: false,
    playedPercentage: null,
  };
  return [item, ...resume.filter((entry) => entry.id !== item.id)];
}
