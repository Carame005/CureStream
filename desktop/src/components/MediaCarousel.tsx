import type { ReactNode } from "react";

export function MediaCarousel({
  title,
  children,
}: {
  title: string;
  children: ReactNode;
}) {
  return (
    <section className="carousel-block">
      <div className="carousel-head">
        <h2 className="section-title">{title}</h2>
      </div>
      <div className="carousel">{children}</div>
    </section>
  );
}
