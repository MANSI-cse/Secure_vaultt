import { useEffect, useState } from 'react';
import { api, errorMessage } from '../api';

export default function SecureLogs() {
  const [logs, setLogs] = useState([]);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/logs')
      .then((response) => setLogs(response.data.logs))
      .catch((requestError) => setError(errorMessage(requestError)));
  }, []);

  return <main className="page">
    <h1 className="neon-title">Secure audit logs</h1>
    {error && <p role="alert" className="error">{error}</p>}
    {!error && logs.length === 0 && <p className="muted">No audit events found.</p>}
    <div className="log-list">
      {logs.map((log) => <article className="cyber-card log-entry" key={log._id}>
        <div><h2>{log.action}</h2><time dateTime={log.timestamp}>{new Date(log.timestamp).toLocaleString()}</time></div>
        <p>{log.details}</p>
        <code>{log.currentHash}</code>
      </article>)}
    </div>
  </main>;
}
