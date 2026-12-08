import { Link, Outlet } from 'react-router-dom'
import './Layout.css'

export default function Layout() {
  return (
    <div className="layout">
      <header className="layout__header">
        <div className="container layout__header-inner">
          <Link to="/" className="layout__brand">
            Loja<span>.</span>
          </Link>
        </div>
      </header>

      <main className="container layout__main">
        <Outlet />
      </main>

      <footer className="layout__footer">
        <div className="container">Projeto de portfólio · E-Commerce Full Stack</div>
      </footer>
    </div>
  )
}
