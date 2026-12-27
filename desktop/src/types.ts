export type ServerConfig = {
  host: string;
  port: number;
};

export type SessionInfo = {
  server: ServerConfig;
  userId: string;
  username: string;
  deviceId: string;
};

export type PublicServerInfo = {
  serverName?: string | null;
  version?: string | null;
  startupWizardCompleted?: boolean | null;
};

export type MediaItem = {
  id: string;
  name: string;
  itemType: string;
  overview?: string | null;
  year?: number | null;
  premiereDate?: string | null;
  path?: string | null;
  seriesName?: string | null;
  seriesId?: string | null;
  seasonId?: string | null;
  indexNumber?: number | null;
  parentIndexNumber?: number | null;
  playbackPositionTicks: number;
  played: boolean;
  collectionType?: string | null;
  childCount?: number | null;
  hasPrimaryImage: boolean;
  hasBackdropImage: boolean;
  backdropItemId?: string | null;
  genres: string[];
  runTimeTicks?: number | null;
  officialRating?: string | null;
  isFavorite: boolean;
  dateCreated?: string | null;
  playedPercentage?: number | null;
};

export type PlaybackSession = {
  itemId: string;
  mediaSourceId: string;
  playSessionId: string;
  streamUrl: string;
  startPositionTicks: number;
  runTimeTicks?: number | null;
};

export type HealthStatus = {
  reachable: boolean;
  health?: string | null;
  serverName?: string | null;
  version?: string | null;
  message: string;
};

export type LogRecord = {
  timestamp?: string;
  level?: string;
  message?: string;
  result?: string;
};

export type ThemePreference = "light" | "dark" | "system";
