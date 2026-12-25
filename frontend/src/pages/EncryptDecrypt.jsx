import { useState } from 'react';
import { api, errorMessage } from '../api';

export default function EncryptDecrypt() {
  const [text, setText] = useState('');
  const [encryptedData, setEncryptedData] = useState('');
  const [decryptedData, setDecryptedData] = useState('');
  const [error, setError] = useState('');

  const encrypt = async (event) => {
    event.preventDefault();
    setError('');
    try {
      const response = await api.post('/crypto/encrypt', { text });
      setEncryptedData(response.data.encryptedData);
      setDecryptedData('');
    } catch (requestError) {
      setError(errorMessage(requestError));
    }
  };

  const decrypt = async (event) => {
    event.preventDefault();
    setError('');
    try {
      const response = await api.post('/crypto/decrypt', { encryptedData });
      setDecryptedData(response.data.decryptedData);
    } catch (requestError) {
      setError(errorMessage(requestError));
    }
  };

  return <main className="page">
    <h1 className="neon-title">Encrypt / Decrypt</h1>
    <div className="cyber-panel">
      <section className="cyber-card">
        <h2>Encrypt text</h2>
        <form onSubmit={encrypt} className="form-stack">
          <label>Plaintext<textarea className="cyber-input" rows="5" required
            value={text} onChange={(event) => setText(event.target.value)} /></label>
          <button className="cyber-button" type="submit">Encrypt with AES-GCM</button>
        </form>
        {encryptedData && <label>Authenticated ciphertext
          <textarea className="cyber-input" rows="5" readOnly value={encryptedData} />
        </label>}
      </section>
      <section className="cyber-card">
        <h2>Decrypt text</h2>
        <form onSubmit={decrypt} className="form-stack">
          <label>IV:tag:ciphertext
            <textarea className="cyber-input" rows="5" required value={encryptedData}
              onChange={(event) => setEncryptedData(event.target.value)} />
          </label>
          <button className="cyber-button" type="submit">Verify and decrypt</button>
        </form>
        {decryptedData && <p className="result"><strong>Plaintext:</strong> {decryptedData}</p>}
      </section>
    </div>
    {error && <p role="alert" className="error">{error}</p>}
  </main>;
}
