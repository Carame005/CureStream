import { useEffect, useRef, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { api, errorMessage } from "../api";
import type { MediaItem, PlaybackSession } from "../types";

function ticksFromSeconds(seconds: number): number {
  return Math.round(seconds * 10_000_000);
}

export function PlayerPage() {
  const { itemId = "" } = useParams();
  const navigate = useNavigate();
  const videoRef = useRef<HTMLVideoElement>(null);
  const [item, setItem] = useState<MediaItem | null>(null);
  const [playback, setPlayback] = useState<PlaybackSession | null>(null);
  const [episodes, setEpisodes] = useState<MediaItem[]>([]);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;
    async function load() {
      try {
        const [detail, session] = await Promise.all([
          api.getItem(itemId),
          api.preparePlayback(itemId),
        ]);
        if (cancelled) return;
        setItem(detail);
        setPlayback(session);
        if (detail.seriesId && detail.seasonId) {
          setEpisodes(await api.getEpisodes(detail.seriesId, detail.seasonId));
        }
      } catch (err) {
        if (!cancelled) setError(errorMessage(err));
      }
    }
    void load();
    return () => {
      cancelled = true;
    };
  }, [itemId]);

  useEffect(() => {
    const video = videoRef.current;
    if (!video || !playback) return;
    const start = playback.startPositionTicks / 10_000_000;
    const onLoaded = () => {
      if (start > 0 && start < video.duration) video.currentTime = start;
    };
    video.addEventListener("loadedmetadata", onLoaded);
    return () => video.removeEventListener("loadedmetadata", onLoaded);
  }, [playback]);

  useEffect(() => {
    if (!playback) return;
    const timer = window.setInterval(() => {
      const video = videoRef.current;
      if (!video) return;
      void api.reportProgress(
        playback.itemId,
        playback.mediaSourceId,
        playback.playSessionId,
        ticksFromSeconds(video.currentTime),
        video.paused,
      );
    }, 10000);
    return () => window.clearInterval(timer);
  }, [playback]);

  async function stopAndLeave() {
    const video = videoRef.current;
    if (playback && video) {
      await api.reportStopped(
        playback.itemId,
        playback.mediaSourceId,
        playback.playSessionId,
        ticksFromSeconds(video.currentTime),
      );
    }
    navigate(item ? `/item/${item.id}` : "/");
  }

  function seekBy(delta: number) {
    const video = videoRef.current;
    if (!video) return;
    video.currentTime = Math.max(0, video.currentTime + delta);
  }

  async function playSibling(offset: number) {
    if (!item || episodes.length === 0) return;
    const index = episodes.findIndex((episode) => episode.id === item.id);
    const next = episodes[index + offset];
    if (!next) return;
    const video = videoRef.current;
    if (playback && video) {
      await api.reportStopped(
        playback.itemId,
        playback.mediaSourceId,
        playback.playSessionId,
        ticksFromSeconds(video.currentTime),
      );
    }
    navigate(`/play/${next.id}`);
  }

  if (error) return <div className="status error">{error}</div>;
  if (!playback) return <div className="status">Preparando reproducción...</div>;

  return (
    <section className="player-wrap">
      <h1 className="page-title">{item?.name ?? "Reproducción"}</h1>
      <video ref={videoRef} src={playback.streamUrl} controls autoPlay />
      <div className="controls">
        <button className="primary" type="button" onClick={() => videoRef.current?.paused ? void videoRef.current?.play() : videoRef.current?.pause()}>
          Reproducir / pausa
        </button>
        <button className="ghost" type="button" onClick={() => seekBy(-10)}>Atrás 10s</button>
        <button className="ghost" type="button" onClick={() => seekBy(10)}>Adelante 10s</button>
        <button className="ghost" type="button" onClick={() => void playSibling(-1)}>Anterior</button>
        <button className="ghost" type="button" onClick={() => void playSibling(1)}>Siguiente</button>
        <label>
          Volumen
          <input
            type="range"
            min="0"
            max="1"
            step="0.05"
            defaultValue="1"
            onChange={(event) => {
              if (videoRef.current) videoRef.current.volume = Number(event.target.value);
            }}
          />
        </label>
        <button className="ghost" type="button" onClick={() => void videoRef.current?.requestFullscreen()}>
          Pantalla completa
        </button>
        <button className="ghost" type="button" onClick={() => void stopAndLeave()}>
          Cerrar
        </button>
      </div>
    </section>
  );
}
