import { invoke } from "@tauri-apps/api/core";
import type {
  HealthStatus,
  LogRecord,
  MediaItem,
  PlaybackSession,
  PublicServerInfo,
  ServerConfig,
  SessionInfo,
} from "./types";

export function imageUrl(itemId: string): string {
  return `http://curestream.localhost/image/${itemId}`;
}

export function backdropUrl(itemId: string): string {
  return `http://curestream.localhost/backdrop/${itemId}`;
}

export const api = {
  getSavedServer: () => invoke<ServerConfig | null>("get_saved_server"),
  getSession: () => invoke<SessionInfo | null>("get_session"),
  saveServer: (host: string, port: number) =>
    invoke<PublicServerInfo>("save_server_config", { host, port }),
  testConnection: (host: string, port: number) =>
    invoke<HealthStatus>("test_connection", { host, port }),
  login: (username: string, password: string) =>
    invoke<SessionInfo>("login", { username, password }),
  logout: () => invoke<void>("logout"),
  getViews: () => invoke<MediaItem[]>("get_views"),
  getLibraryItems: (parentId: string) =>
    invoke<MediaItem[]>("get_library_items", { parentId }),
  getBoxSets: () => invoke<MediaItem[]>("get_boxsets"),
  syncSeriesLayout: () => invoke<void>("sync_series_layout"),
  getLatest: () => invoke<MediaItem[]>("get_latest"),
  getResume: () => invoke<MediaItem[]>("get_resume"),
  searchItems: (term: string) => invoke<MediaItem[]>("search_items", { term }),
  getFavorites: () => invoke<MediaItem[]>("get_favorites"),
  getHistory: () => invoke<MediaItem[]>("get_history"),
  setFavorite: (itemId: string, favorite: boolean) =>
    invoke<void>("set_favorite", { itemId, favorite }),
  getItem: (itemId: string) => invoke<MediaItem>("get_item", { itemId }),
  getSeasons: (seriesId: string) => invoke<MediaItem[]>("get_seasons", { seriesId }),
  getEpisodes: (seriesId: string, seasonId: string) =>
    invoke<MediaItem[]>("get_episodes", { seriesId, seasonId }),
  preparePlayback: (itemId: string) =>
    invoke<PlaybackSession>("prepare_playback", { itemId }),
  reportProgress: (
    itemId: string,
    mediaSourceId: string,
    playSessionId: string,
    positionTicks: number,
    isPaused: boolean,
  ) =>
    invoke<void>("report_progress", {
      itemId,
      mediaSourceId,
      playSessionId,
      positionTicks,
      isPaused,
    }),
  reportStopped: (
    itemId: string,
    mediaSourceId: string,
    playSessionId: string,
    positionTicks: number,
  ) =>
    invoke<void>("report_stopped", {
      itemId,
      mediaSourceId,
      playSessionId,
      positionTicks,
    }),
  checkHealth: () => invoke<HealthStatus>("check_health"),
  getRecentLogs: () => invoke<LogRecord[]>("get_recent_logs"),
  exportDiagnostics: () => invoke<string>("export_diagnostics"),
  getMediaFolders: () => invoke<MediaFolders>("get_media_folders"),
  applyMediaFolders: (moviesPath: string, seriesPath: string) =>
    invoke<MediaFolders>("apply_media_folders", { moviesPath, seriesPath }),
};

export type MediaFolders = {
  moviesPath: string;
  seriesPath: string;
};

export function errorMessage(error: unknown): string {
  if (typeof error === "string") return error;
  if (error instanceof Error) return error.message;
  return "Ha ocurrido un error inesperado";
}
