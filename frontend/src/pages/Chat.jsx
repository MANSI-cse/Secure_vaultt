import { useEffect, useState } from 'react';
import { io } from 'socket.io-client';
import { api, errorMessage } from '../api';
import { decryptMessage, encryptMessage, loadOrCreateIdentity } from '../crypto';

function messageSenderId(message) {
  return typeof message.senderId === 'string' ? message.senderId : message.senderId?._id;
}

export default function Chat() {
  const user = JSON.parse(localStorage.getItem('user') || '{}');
  const [identity, setIdentity] = useState(null);
  const [socket, setSocket] = useState(null);
  const [conversations, setConversations] = useState([]);
  const [selectedConversation, setSelectedConversation] = useState(null);
  const [messages, setMessages] = useState([]);
  const [recipientEmail, setRecipientEmail] = useState('');
  const [draft, setDraft] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    let connection;
    let mounted = true;
    async function initialize() {
      try {
        if (!user.id) throw new Error('Your sign-in session is missing. Please sign in again.');
        const key = await loadOrCreateIdentity(user.id);
        await api.put('/chat/keys', { publicKey: key.publicKey });
        const response = await api.get('/chat/conversations');
        if (!mounted) return;
        setIdentity(key);
        setConversations(response.data.conversations);
        const socketUrl = import.meta.env.VITE_SOCKET_URL
          || `${window.location.protocol}//${window.location.hostname}:5001`;
        connection = io(socketUrl, {
          auth: { token: localStorage.getItem('token') },
        });
        connection.on('room_error', (event) => setError(event.msg));
        connection.on('connect_error', (event) => setError(event.message));
        setSocket(connection);
      } catch (initializationError) {
        if (mounted) setError(errorMessage(initializationError));
      }
    }
    initialize();
    return () => {
      mounted = false;
      connection?.disconnect();
    };
  }, []);

  useEffect(() => {
    if (!identity || !selectedConversation) {
      setMessages([]);
      return;
    }

    let active = true;
    setMessages([]);
    socket?.emit('join_room', selectedConversation.id);
    api.get(`/chat/conversations/${selectedConversation.id}/messages`)
      .then(async (response) => {
        const decrypted = await Promise.all(response.data.messages.map(async (message) => {
          try {
            return {
              ...message,
              text: await decryptMessage(identity, selectedConversation.participant.publicKey, message.encryptedPayload),
            };
          } catch {
            return { ...message, text: '[Unable to decrypt: message authentication failed]' };
          }
        }));
        if (active) setMessages(decrypted);
      })
      .catch((requestError) => { if (active) setError(errorMessage(requestError)); });
    return () => { active = false; };
  }, [identity, selectedConversation, socket]);

  useEffect(() => {
    if (!socket || !identity || !selectedConversation) return undefined;
    const handleMessage = async (message) => {
      if (message.conversationId !== selectedConversation.id &&
        message.conversationId?.toString() !== selectedConversation.id) return;
      try {
        const text = await decryptMessage(
          identity,
          selectedConversation.participant.publicKey,
          message.encryptedPayload,
        );
        setMessages((current) => current.some((item) => item._id === message._id)
          ? current
          : [...current, { ...message, text }]);
      } catch {
        setMessages((current) => current.some((item) => item._id === message._id)
          ? current
          : [...current, { ...message, text: '[Unable to decrypt: message authentication failed]' }]);
      }
    };
    socket.on('receive_message', handleMessage);
    return () => socket.off('receive_message', handleMessage);
  }, [identity, selectedConversation, socket]);

  async function startConversation(event) {
    event.preventDefault();
    setError('');
    try {
      const response = await api.post('/chat/conversations', { email: recipientEmail });
      const conversation = response.data.conversation;
      setConversations((current) => [
        { id: conversation.id, participant: conversation.participant },
        ...current.filter((item) => item.id !== conversation.id),
      ]);
      setSelectedConversation({ id: conversation.id, participant: conversation.participant });
      setRecipientEmail('');
    } catch (requestError) {
      setError(errorMessage(requestError));
    }
  }

  function sendMessage(event) {
    event.preventDefault();
    if (!socket || !selectedConversation || !draft.trim()) return;
    const text = draft.trim();
    setError('');
    encryptMessage(identity, selectedConversation.participant.publicKey, text)
      .then((encryptedPayload) => new Promise((resolve, reject) => {
        socket.emit('send_message', {
          conversationId: selectedConversation.id,
          encryptedPayload,
        }, (response) => response?.success ? resolve() : reject(new Error(response?.msg || 'Message was not sent')));
      }))
      .then(() => setDraft(''))
      .catch((sendError) => setError(errorMessage(sendError)));
  }

  return <main className="page">
    <h1 className="neon-title">End-to-end encrypted chat</h1>
    <div className="chat-layout">
      <aside className="cyber-card conversation-list">
        <form onSubmit={startConversation} className="form-stack">
          <label>Start conversation
            <input className="cyber-input" type="email" required placeholder="recipient@example.com"
              value={recipientEmail} onChange={(event) => setRecipientEmail(event.target.value)} />
          </label>
          <button className="cyber-button" type="submit">New conversation</button>
        </form>
        <h2>Conversations</h2>
        {conversations.map((conversation) => <button key={conversation.id}
          className={`conversation-button${selectedConversation?.id === conversation.id ? ' selected' : ''}`}
          onClick={() => setSelectedConversation(conversation)}>
          {conversation.participant.email}
        </button>)}
      </aside>
      <section className="cyber-card chat-window">
        <h2>{selectedConversation?.participant.email || 'Select a conversation'}</h2>
        <p className="muted">Messages are encrypted in your browser. The server stores ciphertext only.</p>
        <div className="chat-messages" aria-live="polite">
          {messages.map((message) => <p key={message._id}
            className={`message-bubble${messageSenderId(message) === user.id ? ' my-message' : ''}`}>
            {message.text}
          </p>)}
        </div>
        {selectedConversation && <form onSubmit={sendMessage} className="chat-compose">
          <input className="cyber-input" aria-label="Message" value={draft}
            onChange={(event) => setDraft(event.target.value)} placeholder="Write an encrypted message…" />
          <button className="cyber-button" type="submit" disabled={!identity || !draft.trim()}>Send</button>
        </form>}
      </section>
    </div>
    {error && <p role="alert" className="error">{error}</p>}
  </main>;
}
