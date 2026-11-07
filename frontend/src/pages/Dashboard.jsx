import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  PieChart, Pie, Cell, Tooltip, Legend,
  BarChart, Bar, XAxis, YAxis, ResponsiveContainer,
} from 'recharts';
import { useTheme } from '../context/ThemeContext';
import { api } from '../utils/api';
import '../styles/Dashboard.css';

const SEASON_ORDER = ['WINTER', 'SPRING', 'SUMMER', 'FALL'];
const SEASON_COLORS = {
  Winter: '#6aa8d8',
  Spring: '#7cc48a',
  Summer: '#f2b84b',
  Fall: '#d9763f',
};
const BRAND_COLORS = [
  '#E0588D', '#f2b84b', '#6aa8d8', '#7cc48a', '#b07cd8',
  '#d9763f', '#4fb8b0', '#e8837c', '#8a8a8a',
];
const TOP_BRANDS = 8;
const TOP_NOTES = 15;

const tooltipStyles = {
  contentStyle: {
    background: 'var(--bg-secondary)',
    border: '1px solid var(--border)',
    borderRadius: 8,
  },
  itemStyle: { color: 'var(--text-primary)' },
  labelStyle: { color: 'var(--text-primary)' },
};

function capitalize(s) {
  return s.charAt(0) + s.slice(1).toLowerCase();
}

// the backend omits seasons with no perfumes, so fill them in as 0
function normalizeSeasons(list) {
  const counts = new Map(list.map(s => [s.season, s.perfumes]));
  return SEASON_ORDER.map(s => ({
    name: capitalize(s),
    perfumes: counts.get(s) ?? 0,
  }));
}

// top N brands as-is, everything else merged into "Other"
function normalizeBrands(list) {
  const top = list.slice(0, TOP_BRANDS).map(b => ({ name: b.brand, perfumes: b.perfumes }));
  const otherTotal = list.slice(TOP_BRANDS).reduce((sum, b) => sum + b.perfumes, 0);
  if (otherTotal > 0) top.push({ name: 'Other', perfumes: otherTotal });
  return top;
}

function normalizeNotes(list) {
  return list.slice(0, TOP_NOTES).map(n => ({ name: n.note, perfumes: n.perfumes }));
}

export default function Dashboard({ role }) {
  const navigate = useNavigate();
  const { isDark, toggleTheme } = useTheme();
  const isAdmin = role === 'ADMIN';

  const [scope, setScope] = useState('me'); // 'me' | 'all' (admin only)
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);

    const path = scope === 'all' ? '/api/admin/stats' : '/api/stats/me';

    api.get(path)
      .then(async res => {
        if (!res) return; // api.js is already redirecting to /login
        if (!res.ok) throw new Error(`Status ${res.status}`);
        const data = await res.json();
        if (!cancelled) setStats(data);
      })
      .catch(err => {
        console.error(err);
        if (!cancelled) setError('Could not load statistics.');
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => { cancelled = true; };
  }, [scope]);

  const seasons = stats ? normalizeSeasons(stats.seasons) : [];
  const brands = stats ? normalizeBrands(stats.brands) : [];
  const notes = stats ? normalizeNotes(stats.notes) : [];
  const isEmpty = stats && brands.length === 0 && notes.length === 0
    && seasons.every(s => s.perfumes === 0);

  return (
    <div className="dashboard-container">
      <button className="theme-toggle" onClick={toggleTheme} title="Toggle dark mode">
        {isDark ? '☀️' : '🌙'}
      </button>
      <button className="logout-btn" onClick={() => navigate('/')}>
        Back
      </button>

      <div className="dashboard-content">
        <h1>Dashboard</h1>

        {isAdmin && (
          <div className="dashboard-toggle">
            <button
              className={scope === 'me' ? 'active' : ''}
              onClick={() => setScope('me')}
            >
              Mine
            </button>
            <button
              className={scope === 'all' ? 'active' : ''}
              onClick={() => setScope('all')}
            >
              Everyone
            </button>
          </div>
        )}

        {loading && <p className="dashboard-message">Loading...</p>}
        {error && <p className="dashboard-message dashboard-error">{error}</p>}

        {!loading && !error && isEmpty && (
          <p className="dashboard-message">
            {scope === 'all'
              ? 'No perfumes in the system yet.'
              : 'Add some perfumes to see your statistics.'}
          </p>
        )}

        {!loading && !error && stats && !isEmpty && (
          <div className="dashboard-grid">
            <section className="dashboard-card">
              <h2>Perfumes by season</h2>
              <ResponsiveContainer width="100%" height={300}>
                <PieChart>
                  <Pie data={seasons} dataKey="perfumes" nameKey="name"
                       innerRadius={55} outerRadius={100} stroke="var(--bg-secondary)">
                    {seasons.map(s => (
                      <Cell key={s.name} fill={SEASON_COLORS[s.name]} />
                    ))}
                  </Pie>
                  <Tooltip {...tooltipStyles} />
                  <Legend />
                </PieChart>
              </ResponsiveContainer>
            </section>

            <section className="dashboard-card">
              <h2>Perfumes by brand</h2>
              <ResponsiveContainer width="100%" height={300}>
                <PieChart>
                  <Pie data={brands} dataKey="perfumes" nameKey="name"
                       innerRadius={55} outerRadius={100} stroke="var(--bg-secondary)">
                    {brands.map((b, i) => (
                      <Cell key={b.name} fill={BRAND_COLORS[i % BRAND_COLORS.length]} />
                    ))}
                  </Pie>
                  <Tooltip {...tooltipStyles} />
                  <Legend />
                </PieChart>
              </ResponsiveContainer>
            </section>

            <section className="dashboard-card dashboard-wide">
              <h2>Most common notes</h2>
              <ResponsiveContainer width="100%" height={notes.length * 32 + 40}>
                <BarChart data={notes} layout="vertical"
                          margin={{ left: 10, right: 20, top: 5, bottom: 5 }}>
                  <XAxis type="number" allowDecimals={false}
                         tick={{ fill: 'var(--text-secondary)' }}
                         stroke="var(--border)" />
                  <YAxis type="category" dataKey="name" width={110}
                         tick={{ fill: 'var(--text-secondary)' }}
                         stroke="var(--border)" />
                  <Tooltip {...tooltipStyles} cursor={{ fill: 'rgba(224, 88, 141, 0.12)' }} />
                  <Bar dataKey="perfumes" fill="var(--accent)" radius={[0, 4, 4, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </section>
          </div>
        )}
      </div>
    </div>
  );
}