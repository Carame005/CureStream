import {
  Maximize,
  Minimize,
  Pause,
  Play,
  RotateCcw,
  RotateCw,
  SkipBack,
  SkipForward,
  Volume2,
  X,
} from "lucide-react";

function formatTime(seconds: number): string {
  if (!Number.isFinite(seconds) || seconds <= 0) return "0:00";
  const total = Math.floor(seconds);
  const hours = Math.floor(total / 3600);
  const minutes = Math.floor((total % 3600) / 60);
  const secs = total % 60;
  const padded = String(secs).padStart(2, "0");
  return hours > 0 ? `${hours}:${String(minutes).padStart(2, "0")}:${padded}` : `${minutes}:${padded}`;
}

export function PlayerControls({
  title,
  paused,
  currentTime,
  duration,
  volume,
  fullscreen,
  onToggle,
  onSeek,
  onSeekBy,
  onVolume,
  onFullscreen,
  onClose,
  onPrev,
  onNext,
  canPrev,
  canNext,
}: {
  title: string;
  paused: boolean;
  currentTime: number;
  duration: number;
  volume: number;
  fullscreen: boolean;
  onToggle: () => void;
  onSeek: (value: number) => void;
  onSeekBy: (delta: number) => void;
  onVolume: (value: number) => void;
  onFullscreen: () => void;
  onClose: () => void;
  onPrev: () => void;
  onNext: () => void;
  canPrev: boolean;
  canNext: boolean;
}) {
  return (
    <div className="player-overlay">
      <div className="player-overlay-top">
        <h1 className="player-overlay-title">{title}</h1>
      </div>
      <div className="player-overlay-bottom">
        <div className="player-progress-row">
          <span>{formatTime(currentTime)}</span>
          <input
            className="player-progress"
            type="range"
            min={0}
            max={duration || 0}
            step={0.1}
            value={Math.min(currentTime, duration || 0)}
            onChange={(event) => onSeek(Number(event.target.value))}
            aria-label="Progreso"
          />
          <span>{formatTime(duration)}</span>
        </div>
        <div className="player-controls">
          <div className="player-controls-group">
            <button
              className="player-btn"
              type="button"
              onClick={onPrev}
              disabled={!canPrev}
              aria-label="Anterior"
              title="Anterior"
            >
              <SkipBack size={20} />
            </button>
            <button
              className="player-btn"
              type="button"
              onClick={() => onSeekBy(-10)}
              aria-label="Atrás 10 segundos"
              title="Atrás 10 s"
            >
              <RotateCcw size={20} />
              <span className="player-btn-tag">10</span>
            </button>
            <button
              className="player-btn primary"
              type="button"
              onClick={onToggle}
              aria-label={paused ? "Reproducir" : "Pausar"}
              title={paused ? "Reproducir" : "Pausa"}
            >
              {paused ? <Play size={22} /> : <Pause size={22} />}
            </button>
            <button
              className="player-btn"
              type="button"
              onClick={() => onSeekBy(10)}
              aria-label="Adelante 10 segundos"
              title="Adelante 10 s"
            >
              <RotateCw size={20} />
              <span className="player-btn-tag">10</span>
            </button>
            <button
              className="player-btn"
              type="button"
              onClick={onNext}
              disabled={!canNext}
              aria-label="Siguiente"
              title="Siguiente"
            >
              <SkipForward size={20} />
            </button>
          </div>
          <div className="player-controls-group">
            <div className="player-volume">
              <Volume2 size={18} />
              <input
                type="range"
                min="0"
                max="1"
                step="0.05"
                value={volume}
                onChange={(event) => onVolume(Number(event.target.value))}
                aria-label="Volumen"
              />
            </div>
            <button
              className="player-btn"
              type="button"
              onClick={onFullscreen}
              aria-label={fullscreen ? "Salir de pantalla completa" : "Pantalla completa"}
              title={fullscreen ? "Salir de pantalla completa" : "Pantalla completa"}
            >
              {fullscreen ? <Minimize size={20} /> : <Maximize size={20} />}
            </button>
            <button
              className="player-btn"
              type="button"
              onClick={onClose}
              aria-label="Cerrar"
              title="Cerrar"
            >
              <X size={20} />
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
