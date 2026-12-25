import axios from 'axios';

function createClient(baseURL) {
  const client = axios.create({ baseURL });
  client.interceptors.request.use((config) => {
    const token = localStorage.getItem('token');
    if (token) config.headers.Authorization = `Bearer ${token}`;
    return config;
  });
  return client;
}

export const api = createClient(`${import.meta.env.VITE_API_URL || ''}/api`);
export const audioApi = createClient(`${import.meta.env.VITE_AUDIO_API_URL || '/ai-engine'}`);

export function errorMessage(error) {
  return error.response?.data?.msg || error.response?.data?.error || error.message;
}
