export default function Sidebar({ onLogout }) {
  return (
    <nav aria-label="Main navigation">
      <button type="button" onClick={onLogout}>Log out</button>
    </nav>
  );
}
