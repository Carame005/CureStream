import type { MediaItem } from "./types";

export function releaseLabel(item: Pick<MediaItem, "premiereDate" | "year">): string | null {
  if (item.premiereDate) {
    const date = new Date(item.premiereDate);
    if (!Number.isNaN(date.getTime())) {
      return date.toLocaleDateString("es-ES");
    }
  }
  return item.year ? String(item.year) : null;
}
