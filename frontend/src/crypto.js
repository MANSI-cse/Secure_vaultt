const DATABASE_NAME = 'securevault-identity';
const STORE_NAME = 'keys';

function openKeyDatabase() {
  return new Promise((resolve, reject) => {
    const request = indexedDB.open(DATABASE_NAME, 1);
    request.onupgradeneeded = () => request.result.createObjectStore(STORE_NAME);
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}

async function readKey(database, userId) {
  return new Promise((resolve, reject) => {
    const request = database.transaction(STORE_NAME).objectStore(STORE_NAME).get(userId);
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}

async function writeKey(database, userId, value) {
  return new Promise((resolve, reject) => {
    const request = database.transaction(STORE_NAME, 'readwrite')
      .objectStore(STORE_NAME)
      .put(value, userId);
    request.onsuccess = () => resolve();
    request.onerror = () => reject(request.error);
  });
}

export async function loadOrCreateIdentity(userId) {
  const database = await openKeyDatabase();
  let identity = await readKey(database, userId);
  if (!identity) {
    const keyPair = await crypto.subtle.generateKey(
      { name: 'ECDH', namedCurve: 'P-256' },
      false,
      ['deriveKey'],
    );
    identity = {
      privateKey: keyPair.privateKey,
      publicKey: await crypto.subtle.exportKey('jwk', keyPair.publicKey),
    };
    await writeKey(database, userId, identity);
  }
  database.close();
  return identity;
}

async function sharedKey(identity, recipientPublicKey, usage) {
  const publicKey = await crypto.subtle.importKey(
    'jwk',
    recipientPublicKey,
    { name: 'ECDH', namedCurve: 'P-256' },
    false,
    [],
  );
  return crypto.subtle.deriveKey(
    { name: 'ECDH', public: publicKey },
    identity.privateKey,
    { name: 'AES-GCM', length: 256 },
    false,
    [usage],
  );
}

function toBase64(bytes) {
  return btoa(String.fromCharCode(...new Uint8Array(bytes)));
}

export async function encryptMessage(identity, recipientPublicKey, text) {
  const key = await sharedKey(identity, recipientPublicKey, 'encrypt');
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const ciphertext = await crypto.subtle.encrypt(
    { name: 'AES-GCM', iv },
    key,
    new TextEncoder().encode(text),
  );
  return { version: 1, iv: toBase64(iv), ciphertext: toBase64(ciphertext) };
}

export async function decryptMessage(identity, senderPublicKey, payload) {
  if (payload.version !== 1) throw new Error('Unsupported encrypted message version');
  const key = await sharedKey(identity, senderPublicKey, 'decrypt');
  const plaintext = await crypto.subtle.decrypt(
    { name: 'AES-GCM', iv: Uint8Array.from(atob(payload.iv), (char) => char.charCodeAt(0)) },
    key,
    Uint8Array.from(atob(payload.ciphertext), (char) => char.charCodeAt(0)),
  );
  return new TextDecoder().decode(plaintext);
}
