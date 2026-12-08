import axios from 'axios'

// Em desenvolvimento a baseURL é vazia: o proxy do Vite encaminha /api e /actuator para o backend.
// Em produção o Nginx faz o mesmo. Para apontar direto para outro host, defina VITE_API_BASE_URL.
const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '',
  timeout: 10000,
  headers: { 'Content-Type': 'application/json' },
})

export default http
