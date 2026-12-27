import { create } from "zustand";
import type { HealthStatus, ServerConfig, SessionInfo } from "./types";

type AppState = {
  ready: boolean;
  server: ServerConfig | null;
  session: SessionInfo | null;
  health: HealthStatus | null;
  setReady: (ready: boolean) => void;
  setServer: (server: ServerConfig | null) => void;
  setSession: (session: SessionInfo | null) => void;
  setHealth: (health: HealthStatus | null) => void;
};

export const useAppStore = create<AppState>((set) => ({
  ready: false,
  server: null,
  session: null,
  health: null,
  setReady: (ready) => set({ ready }),
  setServer: (server) => set({ server }),
  setSession: (session) => set({ session }),
  setHealth: (health) => set({ health }),
}));
