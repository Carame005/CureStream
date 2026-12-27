import { FormEvent, useEffect, useState } from "react";
import { open } from "@tauri-apps/plugin-dialog";
import { api, errorMessage } from "../api";

export function FoldersPage() {
  const [moviesPath, setMoviesPath] = useState("");
  const [seriesPath, setSeriesPath] = useState("");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api.getMediaFolders()
      .then((folders) => {
        setMoviesPath(folders.moviesPath);
        setSeriesPath(folders.seriesPath);
      })
      .catch((err) => setError(errorMessage(err)));
  }, []);

  async function pick(kind: "movies" | "series") {
    const selected = await open({ directory: true, multiple: false });
    if (typeof selected === "string") {
      if (kind === "movies") setMoviesPath(selected);
      else setSeriesPath(selected);
    }
  }

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError("");
    setMessage("");
    try {
      const folders = await api.applyMediaFolders(moviesPath, seriesPath);
      setMoviesPath(folders.moviesPath);
      setSeriesPath(folders.seriesPath);
      setMessage("Carpetas aplicadas. Jellyfin está escaneando la biblioteca.");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="panel stack" style={{ maxWidth: 720 }}>
      <h1 className="page-title">Carpetas</h1>
      <p className="lede">
        Indica las carpetas de películas y series de este PC. Una carpeta de saga, como Precure, contiene las series. Cada serie lleva su carátula y, dentro, los episodios o las temporadas.
      </p>
      <form className="stack" onSubmit={onSubmit}>
        <label>
          Películas
          <div className="row">
            <input value={moviesPath} onChange={(event) => setMoviesPath(event.target.value)} />
            <button className="ghost" type="button" onClick={() => void pick("movies")}>
              Elegir
            </button>
          </div>
        </label>
        <label>
          Series
          <div className="row">
            <input value={seriesPath} onChange={(event) => setSeriesPath(event.target.value)} />
            <button className="ghost" type="button" onClick={() => void pick("series")}>
              Elegir
            </button>
          </div>
        </label>
        <button className="primary" disabled={busy} type="submit">
          {busy ? "Aplicando..." : "Aplicar carpetas"}
        </button>
      </form>
      {message && <div className="status">{message}</div>}
      {error && <div className="status error">{error}</div>}
    </section>
  );
}
