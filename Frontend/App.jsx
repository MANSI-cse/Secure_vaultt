import React, { useState, useEffect } from 'react';
import { Routes, Route, Navigate, useNavigate } from 'react-router-dom';
import Sidebar from './components/Sidebar';
import Login from './pages/Login';
import Dashboard from './pages/Dashboard';
import EncryptDecrypt from './pages/EncryptDecrypt';
import Steganography from './pages/Steganography';
import AdvancedSteganography from './pages/AdvancedSteganography';
import SecureLogs from './pages/SecureLogs';
import Chat from './pages/Chat';
import './index.css';

const ProtectedRoute = ({ children }) => {
  const token = localStorage.getItem('token');
  return token ? children : <Navigate to="/login" />;
};

function App() {
  const navigate = useNavigate();
  const [isAuthenticated, setIsAuthenticated] = useState(false);

  useEffect(() => {
    const token = localStorage.getItem('token');
    if (token) {
      setIsAuthenticated(true);
    } else {
      setIsAuthenticated(false);
    }
  }, []);

  const handleLogout = () => {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    setIsAuthenticated(false);
    navigate('/login');
  };

  return (
    <div className="app-container">
      {isAuthenticated && <Sidebar onLogout={handleLogout} />}
      <div className="main-content">
        <Routes>
          <Route path="/login" element={<Login onLogin={() => setIsAuthenticated(true)} />} />
          <Route path="/" element={<ProtectedRoute><Dashboard /></ProtectedRoute>} />
          <Route path="/crypto" element={<ProtectedRoute><EncryptDecrypt /></ProtectedRoute>} />
          <Route path="/stego" element={<ProtectedRoute><Steganography /></ProtectedRoute>} />
          <Route path="/ai-stego" element={<ProtectedRoute><AdvancedSteganography /></ProtectedRoute>} />
          <Route path="/logs" element={<ProtectedRoute><SecureLogs /></ProtectedRoute>} />
          <Route path="/chat" element={<ProtectedRoute><Chat /></ProtectedRoute>} />
        </Routes>
      </div>
    </div>
  );
}

export default App;
