import { useState, useEffect } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import Home from './pages/Home';
import Collection from './pages/Collection';
import Add from './pages/Add';
import Edit from './pages/Edit';
import Layer from './pages/Layer';
import Filter from './pages/Filter';
import Login from './pages/Login';
import Register from './pages/Register';
import Catalogue from './pages/Catalogue';
import Recommendations from './pages/Recommendations';
import { ThemeProvider } from './context/ThemeContext';
import { tryRefresh, api, setAccessToken } from './utils/api';
import './styles/theme.css';
import './styles/App.css';
import Dashboard from './pages/Dashboard';

function ProtectedRoute({ user, children }) {
  if (user === null) return <Navigate to="/login" replace />; // not logged in
  if (user === undefined) return null; // still checking
  return children;
}

function App() {
  const [user, setUser] = useState(undefined); // undefined = checking, null = not logged in, string = username
  const [role, setRole]=useState(null);
  useEffect(() => {
   tryRefresh()
         .then(data => {
           if (data) {
             setUser(data.username);
             setRole(data.role);
           } else {
             setUser(null);
           }
         })
      .catch(() => setUser(null));
  }, []);

  function handleLogin(username, role) {
    setUser(username);
    setRole(role);
  }

  async function handleLogout() {
      try {
        await api.post('/api/auth/logout');
      } catch (error) {
        console.error('Logout request failed:', error);
      } finally {
        setAccessToken(null);
        setUser(null);
        setRole(null);
      }
    }

  return (
    <ThemeProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={
            user ? <Navigate to="/" replace /> : // already logged in, skip login page
            <Login onLogin={handleLogin} />
          } />
            <Route path="/register" element={
                  user ? <Navigate to="/" replace /> :
                  <Register />
            } />
          <Route path="/" element={
            <ProtectedRoute user={user}>
              <Home onLogout={handleLogout} user={user} />
            </ProtectedRoute>
          } />
          <Route path="/collection" element={
            <ProtectedRoute user={user}>
              <Collection />
            </ProtectedRoute>
          } />
          <Route path="/add" element={
            <ProtectedRoute user={user}>
              <Add />
            </ProtectedRoute>
          } />
          <Route path="/edit/:id" element={
            <ProtectedRoute user={user}>
              <Edit />
            </ProtectedRoute>
          } />
          <Route path="/layer/:id" element={
            <ProtectedRoute user={user}>
              <Layer />
            </ProtectedRoute>
          } />
          <Route path="/filter" element={
            <ProtectedRoute user={user}>
              <Filter />
            </ProtectedRoute>
          } />
            <Route path="/dashboard" element={
              <ProtectedRoute user={user}>
                <Dashboard role={role} />
              </ProtectedRoute>
            } />
        <Route path="/catalogue" element={
          <ProtectedRoute user={user}>
            <Catalogue />
          </ProtectedRoute>
        } />
        <Route path="/recommendations" element={
          <ProtectedRoute user={user}>
            <Recommendations />
          </ProtectedRoute>
        } />
        </Routes>
      </BrowserRouter>
    </ThemeProvider>
  );
}

export default App;