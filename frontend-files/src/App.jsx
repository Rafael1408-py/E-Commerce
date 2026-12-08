import { Route, Routes } from 'react-router-dom'
import Layout from './components/layout/Layout.jsx'
import SystemStatus from './pages/SystemStatus.jsx'

// As rotas reais da loja entram a partir da Etapa 1. Por ora, a raiz mostra o estado do backend.
export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<SystemStatus />} />
      </Route>
    </Routes>
  )
}
