import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { motion } from 'framer-motion';
import { api } from '../utils/api';
import { formatText } from '../utils/formatText';
import '../styles/Catalogue.css';

const PAGE_SIZE = 20;

export default function Catalogue() {
  const [query, setQuery] = useState('');
  const [submittedQuery, setSubmittedQuery] = useState('');
  const [results, setResults] = useState([]);
  const [page, setPage] = useState(0);
  const [hasMore, setHasMore] = useState(false);
  const [loading, setLoading] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [addingId, setAddingId] = useState(null);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');
  const navigate = useNavigate();

  async function fetchPage(searchTerm, pageNum, append = false) {
    if (!searchTerm.trim()) return;
    append ? setLoadingMore(true) : setLoading(true);
    setError('');

    try {
      const params = new URLSearchParams({
        q: searchTerm.trim(),
        page: String(pageNum),
        size: String(PAGE_SIZE),
      });
      const res = await api.get(`/api/catalogue?${params}`);
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Search failed');

      setResults((prev) => (append ? [...prev, ...data] : data));
      setPage(pageNum);
      setHasMore(data.length === PAGE_SIZE);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
      setLoadingMore(false);
    }
  }

  function handleSearch(e) {
    e.preventDefault();
    if (!query.trim()) return;
    setSubmittedQuery(query.trim());
    setToast('');
    fetchPage(query.trim(), 0, false);
  }

  async function handleAdd(item) {
    setAddingId(item.id);
    setError('');
    setToast('');

    try {
      const res = await api.post(`/api/catalogue/${item.id}/add`);
      const data = await res.json();

      if (!res.ok) {
        throw new Error(data.error || 'Could not add perfume');
      }

      setResults((prev) =>
        prev.map((p) => (p.id === item.id ? { ...p, owned: true } : p))
      );
      setToast(data.message || `Added ${formatText(item.name)} to your collection!`);
    } catch (err) {
      setError(err.message);
    } finally {
      setAddingId(null);
    }
  }

  return (
    <motion.div
      className="catalogue-container"
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.3 }}
    >
      <div className="catalogue-header">
        <button className="back-btn" onClick={() => navigate('/collection')}>← Back</button>
        <h1>Global Catalogue</h1>
        <div style={{ width: '80px' }} />
      </div>

      <form className="catalogue-search-bar" onSubmit={handleSearch}>
        <input
          type="text"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Search by perfume or brand (e.g. moschino / libre)..."
        />
        <button type="submit" disabled={loading || !query.trim()}>
          {loading ? 'Searching...' : 'Search'}
        </button>
      </form>

      {error && <div className="status-banner error-banner">{error}</div>}
      {toast && <div className="status-banner success-banner">{toast}</div>}

      {!loading && submittedQuery && results.length === 0 && !error && (
        <p className="empty-hint">No perfumes found for "{submittedQuery}".</p>
      )}

      <div className="catalogue-grid">
        {results.map((item) => (
          <motion.div
            key={item.id}
            className="catalogue-card"
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
          >
            <div className="card-top">
              <span className="card-brand">{formatText(item.brand)}</span>
              <div className="card-badges">
                {item.gender && <span className="badge">{formatText(item.gender)}</span>}
                {item.bodyMist && <span className="badge mist-badge">Body Mist</span>}
              </div>
            </div>

            <h3 className="card-title">{formatText(item.name)}</h3>

            <div className="card-footer">
              <span className="catalogue-rating">
                {item.rating != null ? `★ ${Number(item.rating).toFixed(2)} / 5` : 'No rating'}
              </span>

              <button
                className={`card-add-btn ${item.owned ? 'owned' : ''}`}
                disabled={item.owned || addingId === item.id}
                onClick={() => handleAdd(item)}
              >
                {item.owned
                  ? 'In collection'
                  : addingId === item.id
                  ? 'Adding...'
                  : '+ Add'}
              </button>
            </div>
          </motion.div>
        ))}
      </div>

      {hasMore && (
        <div className="load-more-wrap">
          <button
            className="load-more-btn"
            disabled={loadingMore}
            onClick={() => fetchPage(submittedQuery, page + 1, true)}
          >
            {loadingMore ? 'Loading...' : 'Load more'}
          </button>
        </div>
      )}
    </motion.div>
  );
}