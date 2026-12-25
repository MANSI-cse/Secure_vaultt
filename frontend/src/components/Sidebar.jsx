import { NavLink } from 'react-router-dom';

export default function Sidebar({ onLogout }) {
  return (
    <nav className="sidebar" aria-label="Main navigation">
      <h2 className="sidebar-title">SecureVault</h2>
      <NavLink className="nav-item" to="/">Dashboard</NavLink>
      <NavLink className="nav-item" to="/crypto">Encrypt / decrypt</NavLink>
      <NavLink className="nav-item" to="/stego">Audio hiding</NavLink>
      <NavLink className="nav-item" to="/chat">Secure chat</NavLink>
      <NavLink className="nav-item" to="/logs">Audit logs</NavLink>
      <button className="cyber-button logout-button" type="button" onClick={onLogout}>Log out</button>
    </nav>
  );
}
