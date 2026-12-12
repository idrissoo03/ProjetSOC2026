// État vide : une phrase simple, par exemple « Aucune alerte ouverte. »
export default function Vide({ children }) {
  return <p className="vide">{children}</p>;
}
