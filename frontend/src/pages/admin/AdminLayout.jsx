import { NavLink, Outlet } from 'react-router-dom'
import './Admin.css'

const LINKS = [
  { to: '/admin', label: 'Dashboard', end: true },
  { to: '/admin/pedidos', label: 'Pedidos' },
  { to: '/admin/produtos', label: 'Produtos' },
  { to: '/admin/categorias', label: 'Categorias' },
  { to: '/admin/usuarios', label: 'Usuários' },
]

/** Moldura do painel: título, navegação entre seções e conteúdo. */
export default function AdminLayout() {
  return (
    <section className="admin">
      <header className="admin__header">
        <div>
          <h1>Painel administrativo</h1>
          <p>Gestão da loja, pedidos e indicadores de vendas.</p>
        </div>
      </header>

      <nav className="admin__nav" aria-label="Seções do painel">
        {LINKS.map((link) => (
          <NavLink
            key={link.to}
            to={link.to}
            end={link.end}
            className={({ isActive }) => (isActive ? 'is-active' : '')}
          >
            {link.label}
          </NavLink>
        ))}
      </nav>

      <Outlet />
    </section>
  )
}
