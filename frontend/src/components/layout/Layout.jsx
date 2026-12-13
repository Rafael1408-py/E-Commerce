import { Link, Outlet, useNavigate } from 'react-router-dom'
import { useAuth } from '../../context/AuthContext.jsx'
import MiniCart from '../cart/MiniCart.jsx'
import './Layout.css'

export default function Layout() {
  const { isAuthenticated, user, logout } = useAuth()
  const navigate = useNavigate()

  async function handleLogout() {
    await logout()
    navigate('/')
  }

  return (
    <div className="layout">
      <header className="layout__header">
        <div className="container layout__header-inner">
          <Link to="/" className="layout__brand">
            Loja<span>.</span>
          </Link>

          <nav className="layout__nav">
            <Link to="/catalogo">Catálogo</Link>
            <MiniCart />
            {isAuthenticated ? (
              <>
                <span className="layout__user">{user?.name}</span>
                {user?.role === 'ADMIN' && <Link to="/admin">Admin</Link>}
                <Link to="/pedidos">Pedidos</Link>
                <Link to="/perfil">Perfil</Link>
                <button type="button" className="layout__logout" onClick={handleLogout}>
                  Sair
                </button>
              </>
            ) : (
              <>
                <Link to="/login">Entrar</Link>
                <Link to="/cadastro" className="layout__cta">
                  Criar conta
                </Link>
              </>
            )}
          </nav>
        </div>
      </header>

      <main className="container layout__main">
        <Outlet />
      </main>

      <footer className="layout__footer">
        <div className="container layout__footer-inner">
          <span>Projeto de portfólio · E-Commerce Full Stack</span>
          <Link to="/status">Status do sistema</Link>
        </div>
      </footer>
    </div>
  )
}
