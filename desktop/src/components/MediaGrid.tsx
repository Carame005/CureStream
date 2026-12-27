import type { MediaItem } from "../types";
import { MediaCard } from "./MediaCard";

export function MediaGrid({ items }: { items: MediaItem[] }) {
  return (
    <div className="grid">
      {items.map((item) => (
        <MediaCard key={item.id} item={item} to={`/item/${item.id}`} />
      ))}
    </div>
  );
}
