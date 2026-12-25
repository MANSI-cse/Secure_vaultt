import { useState } from 'react';
import { audioApi, errorMessage } from '../api';

export default function Steganography() {
  const [mode, setMode] = useState('audio-encode');
  const [audio, setAudio] = useState(null);
  const [message, setMessage] = useState('');
  const [password, setPassword] = useState('');
  const [dnaSequence, setDnaSequence] = useState('');
  const [result, setResult] = useState('');
  const [downloadUrl, setDownloadUrl] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(event) {
    event.preventDefault();
    const needsAudio = mode !== 'dna-encode' && mode !== 'dna-decode';
    if (needsAudio && !audio) {
      setError('Choose a WAV audio file first.');
      return;
    }
    const data = new FormData();
    if (needsAudio) data.append('audio', audio);
    if (mode.includes('encode') || mode === 'audio-encode' || mode === 'ultrasonic-encode') {
      data.append('message', message);
    }
    if (mode === 'dna-encode' || mode === 'dna-decode') data.append('password', password);
    if (mode === 'dna-decode') data.append('dna_sequence', dnaSequence);
    setError('');
    setResult('');
    setDownloadUrl('');
    setBusy(true);
    try {
      let path;
      if (mode === 'dna-encode' || mode === 'dna-decode') {
        path = `/api/stego/dna-${mode.endsWith('encode') ? 'encode' : 'decode'}`;
      } else if (mode === 'emotion') {
        path = '/api/ai/emotion';
      } else {
        path = `/api/stego/${mode}`;
      }
      const response = await audioApi.post(path, data);
      if (response.data.encoded_audio_url) {
        setResult('Encoded audio is ready for download.');
        setDownloadUrl(response.data.encoded_audio_url);
      } else if (response.data.dna_sequence) {
        setResult(response.data.dna_sequence);
      } else if (response.data.message) {
        setResult(response.data.message);
      } else if (response.data.emotion) {
        setResult(`${response.data.emotion} (${Math.round(response.data.confidence * 100)}% confidence)`);
      } else if (response.data.metrics) {
        setResult(`Audio encoded successfully (${response.data.metrics.capacity_used_percent}% capacity used).`);
        setDownloadUrl(response.data.encoded_audio_url);
      }
    } catch (requestError) {
      setError(errorMessage(requestError));
    } finally {
      setBusy(false);
    }
  }

  async function downloadEncodedAudio() {
    setError('');
    try {
      const response = await audioApi.get(downloadUrl, { responseType: 'blob' });
      const objectUrl = URL.createObjectURL(response.data);
      const link = document.createElement('a');
      link.href = objectUrl;
      link.download = 'securevault-encoded.wav';
      link.click();
      URL.revokeObjectURL(objectUrl);
    } catch (requestError) {
      setError(errorMessage(requestError));
    }
  }

  return <main className="page">
    <h1 className="neon-title">Audio, DNA and emotion tools</h1>
    <section className="cyber-card form-stack">
      <label>Tool
        <select className="cyber-input" value={mode} onChange={(event) => {
          setMode(event.target.value);
          setResult('');
          setDownloadUrl('');
          setError('');
        }}>
          <option value="audio-encode">Audio LSB encode</option>
          <option value="audio-decode">Audio LSB decode</option>
          <option value="dna-encode">Encrypted DNA encode</option>
          <option value="dna-decode">Encrypted DNA decode</option>
          <option value="ultrasonic-encode">Ultrasonic encode</option>
          <option value="ultrasonic-decode">Ultrasonic decode</option>
          <option value="emotion">Speech emotion</option>
        </select>
      </label>
      <form onSubmit={submit} className="form-stack">
        {mode !== 'dna-encode' && mode !== 'dna-decode' && <>
          <label>WAV file<input className="cyber-input" type="file" accept=".wav,audio/wav"
            onChange={(event) => setAudio(event.target.files?.[0] || null)} /></label>
        </>}
        {(mode === 'audio-encode' || mode === 'ultrasonic-encode') && <>
          <label>Message<textarea className="cyber-input" rows="4" value={message}
            onChange={(event) => setMessage(event.target.value)} /></label>
        </>}
        {(mode === 'dna-encode' || mode === 'dna-decode') && <>
          {mode === 'dna-encode' && <label>Message<textarea className="cyber-input" rows="4"
            value={message} onChange={(event) => setMessage(event.target.value)} /></label>}
          {mode === 'dna-decode' && <label>DNA sequence<textarea className="cyber-input" rows="4"
            value={dnaSequence} onChange={(event) => setDnaSequence(event.target.value)} /></label>}
          <label>Password<input className="cyber-input" type="password" minLength={8}
            value={password} onChange={(event) => setPassword(event.target.value)} /></label>
        </>}
        <button className="cyber-button" type="submit" disabled={busy}>
          {busy ? 'Working…' : 'Run'}
        </button>
      </form>
      {result && <p role="status" className="result">{result}</p>}
      {downloadUrl && <button className="cyber-button" onClick={downloadEncodedAudio}>Download encoded WAV</button>}
      {error && <p role="alert" className="error">{error}</p>}
    </section>
  </main>;
}
