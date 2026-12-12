// Chargement : du texte, sans animation (seule la ligne qui devient critique s'anime).
export default function Chargement({ children = 'Chargement…' }) {
  return (
    <p className="chargement" role="status">
      {children}
    </p>
  );
}
