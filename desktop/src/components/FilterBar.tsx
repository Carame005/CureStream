export function FilterBar({
  genres,
  years,
  genre,
  year,
  sort,
  onGenre,
  onYear,
  onSort,
}: {
  genres: string[];
  years: string[];
  genre: string;
  year: string;
  sort: string;
  onGenre: (value: string) => void;
  onYear: (value: string) => void;
  onSort: (value: string) => void;
}) {
  return (
    <div className="filterbar">
      <label>
        Género
        <select value={genre} onChange={(event) => onGenre(event.target.value)}>
          <option value="">Todos</option>
          {genres.map((entry) => (
            <option key={entry} value={entry}>{entry}</option>
          ))}
        </select>
      </label>
      <label>
        Año
        <select value={year} onChange={(event) => onYear(event.target.value)}>
          <option value="">Todos</option>
          {years.map((entry) => (
            <option key={entry} value={entry}>{entry}</option>
          ))}
        </select>
      </label>
      <label>
        Orden
        <select value={sort} onChange={(event) => onSort(event.target.value)}>
          <option value="name">Alfabético</option>
          <option value="year">Año</option>
          <option value="added">Fecha de incorporación</option>
        </select>
      </label>
    </div>
  );
}
