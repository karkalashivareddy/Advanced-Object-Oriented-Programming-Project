/** Static route fallback used only while a lazy-loaded page module is fetched. */
export function RouteFallback() {
  return (
    <p className="route-fallback" role="status" aria-live="polite">Loading page…</p>
  );
}
