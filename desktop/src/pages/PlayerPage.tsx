import { useEffect, useRef, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { api, errorMessage } from "../api";
import { PlayerControls } from "../components/PlayerControls";
import { ErrorState, LoadingState } from "../components/States";
import type { MediaItem, PlaybackSession } from "../types";
import { isAppFullscreen, onWindowResized, setAppFullscreen } from "../window";

function ticksFromSeconds(seconds: number): number {
  return Math.round(seconds * 10_000_000);
}

export function PlayerPage() {
  const { itemId = "" } = useParams();
  const navigate = useNavigate();
  const videoRef = useRef<HTMLVideoElement>(null);
  const stageRef = useRef<HTMLDivElement>(null);
  const idleTimer = useRef<number | null>(null);
  const [item, setItem] = useState<MediaItem | null>(null);
  const [playback, setPlayback] = useState<PlaybackSession | null>(null);
  const [episodes, setEpisodes] = useState<MediaItem[]>([]);
  const [error, setError] = useState("");
  const [paused, setPaused] = useState(false);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [volume, setVolume] = useState(1);
  const [idle, setIdle] = useState(false);
  const [fullscreen, setFullscreen] = useState(false);
  const fullscreenRef = useRef(false);
  fullscreenRef.current = fullscreen;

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
      setDuration(video.duration || 0);
    };
    const onTime = () => {
      setCurrentTime(video.currentTime);
      setPaused(video.paused);
    };
    video.addEventListener("loadedmetadata", onLoaded);
    video.addEventListener("timeupdate", onTime);
    video.addEventListener("play", onTime);
    video.addEventListener("pause", onTime);
    return () => {
      video.removeEventListener("loadedmetadata", onLoaded);
      video.removeEventListener("timeupdate", onTime);
      video.removeEventListener("play", onTime);
      video.removeEventListener("pause", onTime);
    };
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

  useEffect(() => {
    let disposed = false;
    let unlisten: (() => void) | null = null;

    async function syncFullscreen() {
      const native = await isAppFullscreen();
      if (disposed) return;
      setFullscreen(native || Boolean(document.fullscreenElement));
    }

    function onDocumentFullscreenChange() {
      void (async () => {
        const active = Boolean(document.fullscreenElement);
        await setAppFullscreen(active);
        await syncFullscreen();
      })();
    }

    document.addEventListener("fullscreenchange", onDocumentFullscreenChange);
    void (async () => {
      unlisten = await onWindowResized(() => void syncFullscreen());
      await syncFullscreen();
    })();

    return () => {
      disposed = true;
      document.removeEventListener("fullscreenchange", onDocumentFullscreenChange);
      unlisten?.();
    };
  }, []);

  useEffect(() => {
    if (!fullscreen) return;
    function onKeyDown(event: KeyboardEvent) {
      if (event.key !== "Escape") return;
      void (async () => {
        await setAppFullscreen(false);
        if (document.fullscreenElement) await document.exitFullscreen().catch(() => undefined);
        setFullscreen(false);
      })();
    }
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [fullscreen]);

  useEffect(() => {
    return () => {
      if (!fullscreenRef.current) return;
      void setAppFullscreen(false);
      if (document.fullscreenElement) void document.exitFullscreen().catch(() => undefined);
    };
  }, []);

  function bumpIdle() {
    setIdle(false);
    if (idleTimer.current) window.clearTimeout(idleTimer.current);
    idleTimer.current = window.setTimeout(() => setIdle(true), 2500);
  }

  async function toggleFullscreen() {
    bumpIdle();
    const next = !fullscreen;
    setFullscreen(next);
    const native = await setAppFullscreen(next);
    if (native) return;
    const stage = stageRef.current;
    if (next) {
      if (!stage) {
        setFullscreen(false);
        return;
      }
      await stage.requestFullscreen().catch(() => setFullscreen(false));
    } else if (document.fullscreenElement) {
      await document.exitFullscreen().catch(() => undefined);
    }
  }

  useEffect(() => {
    bumpIdle();
    return () => {
      if (idleTimer.current) window.clearTimeout(idleTimer.current);
    };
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

  if (error) return <ErrorState message={error} />;
  if (!playback) return <LoadingState label="Preparando reproducción..." />;

  const index = item ? episodes.findIndex((episode) => episode.id === item.id) : -1;

  return (
    <section className="player-wrap">
      <div
        ref={stageRef}
        className={`player-stage${idle && !paused ? " idle" : ""}`}
        onMouseMove={bumpIdle}
        onFocus={bumpIdle}
      >
        <video ref={videoRef} src={playback.streamUrl} autoPlay />
        <PlayerControls
          title={item?.name ?? "Reproducción"}
          fullscreen={fullscreen}
          paused={paused}
          currentTime={currentTime}
          duration={duration}
          volume={volume}
          onToggle={() => {
            const video = videoRef.current;
            if (!video) return;
            if (video.paused) void video.play();
            else video.pause();
          }}
          onSeek={(value) => {
            if (videoRef.current) videoRef.current.currentTime = value;
          }}
          onSeekBy={seekBy}
          onVolume={(value) => {
            setVolume(value);
            if (videoRef.current) videoRef.current.volume = value;
          }}
          onFullscreen={() => void toggleFullscreen()}
          onClose={() => void stopAndLeave()}
          onPrev={() => void playSibling(-1)}
          onNext={() => void playSibling(1)}
          canPrev={index > 0}
          canNext={index >= 0 && index < episodes.length - 1}
        />
      </div>
    </section>
  );
}
