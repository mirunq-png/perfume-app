import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { motion } from 'framer-motion';
import { api } from '../utils/api';
import { formatText } from '../utils/formatText';
import '../styles/Recommendations.css';

export default function Recommendations() {
  const [mode, setMode] = useState('similar');
  const [season, setSeason] = useState('any');
  const [gender, setGender] = useState('any');
  const [limit, setLimit] = useState(5);
  const [notesInput, setNotesInput] = useState('');

  const [appliedNotes, setAppliedNotes] = useState([]);
  const [recs, setRecs] = useState([]);
  const [hasSearched, setHasSearched] = useState(false);
  const [addedIds, setAddedIds] = useState(new Set());
  const [addingId, setAddingId] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');
  const navigate = useNavigate();

  async function fetchRecommendations(e) {
    if (e) e.preventDefault();
    setLoading(true);
    setError('');
    setToast('');
    setHasSearched(true);

    const parsedNotes = [
      ...new Set(
        notesInput
          .split(',')
          .map((n) => n.trim().toUpperCase())
          .filter(Boolean)
      ),
    ].slice(0, 5);

    setAppliedNotes(parsedNotes);

    try {
      const params = new URLSearchParams({
        mode,
        limit: String(limit),
      });
      if (season !== 'any') params.set('season', season);
      if (gender !== 'any') params.set('gender', gender);
      parsedNotes.forEach((note) => params.append('notes', note));

      const res = await api.get(`/api/recommendation?${params}`);
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Failed to load recommendations');
      setRecs(data);
    } catch (err) {
      setError(err.message);
      setRecs([]);
    } finally {
      setLoading(false);
    }
  }

  async function handleAdd(rec) {
    setAddingId(rec.id);
    setError('');
    setToast('');

    try {
      const res = await api.post(`/api/catalogue/${rec.id}/add`);
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Could not add perfume');

      setAddedIds((prev) => new Set(prev).add(rec.id));
      setToast(data.message || `Added ${formatText(rec.name)} to your collection!`);
    } catch (err) {
      setError(err.message);
    } finally {
      setAddingId(null);
    }
  }

  return (
    <motion.div
      className="recs-container"
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.3 }}
    >
      <div className="recs-header">
        <button className="back-btn" onClick={() => navigate('/')}>← Back</button>
        <h1>Recommendations</h1>
        <div style={{ width: '80px' }} />
      </div>

      <form className="recs-controls" onSubmit={fetchRecommendations}>
        <div className="mode-toggle" role="group" aria-label="Recommendation mode">
          <button
            type="button"
            className={mode === 'similar' ? 'active' : ''}
            onClick={() => setMode('similar')}
          >
            Similar to mine
          </button>
          <button
            type="button"
            className={mode === 'new' ? 'active' : ''}
            onClick={() => setMode('new')}
          >
            Discover new
          </button>
        </div>

        <div className="recs-filters">
          <label>
            Season
            <select value={season} onChange={(e) => setSeason(e.target.value)}>
              <option value="any">Any</option>
              <option value="winter">Winter</option>
              <option value="spring">Spring</option>
              <option value="summer">Summer</option>
              <option value="fall">Fall</option>
            </select>
          </label>

          <label>
            Gender
            <select value={gender} onChange={(e) => setGender(e.target.value)}>
              <option value="any">Any</option>
              <option value="female">Female</option>
              <option value="male">Male</option>
              <option value="unisex">Unisex</option>
            </select>
          </label>

          <label>
            Results
            <select value={limit} onChange={(e) => setLimit(Number(e.target.value))}>
              {[5, 10, 15, 20].map((n) => (
                <option key={n} value={n}>{n}</option>
              ))}
            </select>
          </label>

          <label className="notes-filter-label">
            Notes (up to 5, comma-separated)
            <input
              type="text"
              value={notesInput}
              onChange={(e) => setNotesInput(e.target.value)}
              placeholder="e.g. vanilla, musk"
            />
          </label>

          <button
            type="submit"
            className="recs-search-btn"
            disabled={loading}
          >
            {loading ? 'Searching...' : 'Search'}
          </button>
        </div>
      </form>

      {error && <div className="status-banner error-banner">{error}</div>}
      {toast && <div className="status-banner success-banner">{toast}</div>}

      {loading && <p className="recs-loading">Finding perfumes for you...</p>}

      {!loading && !error && hasSearched && recs.length === 0 && (
        <p className="empty-hint">No recommendations matched those filters.</p>
      )}

      <div className="recs-list">
        {recs.map((rec) => {
          const isAdded = addedIds.has(rec.id);
          return (
            <motion.div
              key={rec.id}
              className="rec-card"
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
            >
              <div className="rec-main">
                <div className="rec-meta">
                  <span className="card-brand">{formatText(rec.brand)}</span>
                  {rec.gender && (
                    <span className="rec-gender">· {formatText(rec.gender)}</span>
                  )}
                  {rec.rating != null && (
                    <span className="catalogue-rating">
                      · ★ {Number(rec.rating).toFixed(2)} / 5
                    </span>
                  )}
                </div>

                <h3 className="card-title">{formatText(rec.name)}</h3>
                <p className="rec-explanation">{rec.explanation}</p>
                {appliedNotes.length > 0 && (
                  <p className="rec-includes">
                    Includes: {appliedNotes.join(', ')}
                  </p>
                )}
              </div>

              <div className="rec-side">
                {rec.score != null && (
                  <div className="rec-score">
                    <span className="score-value">{Math.round(rec.score)}%</span>
                    <span className="score-label">match</span>
                  </div>
                )}

                <button
                  className={`card-add-btn ${isAdded ? 'owned' : ''}`}
                  disabled={isAdded || addingId === rec.id}
                  onClick={() => handleAdd(rec)}
                >
                  {isAdded
                    ? 'Added'
                    : addingId === rec.id
                    ? 'Adding...'
                    : '+ Add to collection'}
                </button>
              </div>
            </motion.div>
          );
        })}
      </div>
    </motion.div>
  );
}