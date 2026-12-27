import { api } from "./api";
import type { MediaItem } from "./types";

export async function seriesCatalog(parentId: string): Promise<MediaItem[]> {
  const [series, boxsets] = await Promise.all([api.getLibraryItems(parentId), api.getBoxSets()]);
  const grouped = new Set<string>();
  const cards: MediaItem[] = [];
  for (const boxset of boxsets) {
    const children = await api.getLibraryItems(boxset.id);
    const members = children.filter((child) => child.itemType === "Series");
    if (members.length === 0) continue;
    cards.push(boxset);
    members.forEach((member) => grouped.add(member.id));
  }
  for (const item of series) {
    if (!grouped.has(item.id)) cards.push(item);
  }
  return cards;
}

export function applyCatalogFilters(
  items: MediaItem[],
  options: { query: string; genre: string; year: string; sort: string },
): MediaItem[] {
  const query = options.query.trim().toLowerCase();
  let next = items.filter((item) => {
    const matchesQuery = !query || item.name.toLowerCase().includes(query);
    const matchesGenre = !options.genre || item.genres.includes(options.genre);
    const matchesYear = !options.year || String(item.year ?? "") === options.year;
    return matchesQuery && matchesGenre && matchesYear;
  });
  next = [...next].sort((a, b) => {
    if (options.sort === "year") return (b.year ?? 0) - (a.year ?? 0);
    if (options.sort === "added") {
      return (b.dateCreated ?? "").localeCompare(a.dateCreated ?? "");
    }
    return a.name.localeCompare(b.name, "es");
  });
  return next;
}

export function uniqueGenres(items: MediaItem[]): string[] {
  return [...new Set(items.flatMap((item) => item.genres))].sort((a, b) => a.localeCompare(b, "es"));
}

export function uniqueYears(items: MediaItem[]): string[] {
  return [...new Set(items.map((item) => item.year).filter((year): year is number => Boolean(year)))]
    .sort((a, b) => b - a)
    .map(String);
}
