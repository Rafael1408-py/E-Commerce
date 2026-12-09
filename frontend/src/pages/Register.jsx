import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'
import './AuthPages.css'

export default function Register() {
  const { register } = useAuth()
  const navigate = useNavigate()
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const [error, setError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  function handleChange(event) {
    const { name, value } = event.target
    setForm((current) => ({ ...current, [name]: value }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      await register(form.name, form.email, form.password)
      navigate('/perfil', { replace: true })
    } catch (err) {
      const detail = err.response?.data?.detail
      setError(detail ?? 'Não foi possível criar a conta. Tente novamente.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <section className="auth">
      <h1>Criar conta</h1>
      <p className="auth__hint">Leva menos de um minuto. Depois você completa seus endereços.</p>

      <form className="auth__form" onSubmit={handleSubmit}>
        <label className="auth__field">
          Nome
          <input
            type="text"
            name="name"
            autoComplete="name"
            value={form.name}
            onChange={handleChange}
            required
          />
        </label>

        <label className="auth__field">
          E-mail
          <input
            type="email"
            name="email"
            autoComplete="email"
            value={form.email}
            onChange={handleChange}
            required
          />
        </label>

        <label className="auth__field">
          Senha
          <input
            type="password"
            name="password"
            autoComplete="new-password"
            minLength={6}
            value={form.password}
            onChange={handleChange}
            required
          />
          <span className="auth__hint auth__hint--small">Mínimo de 6 caracteres.</span>
        </label>

        {error && <p className="auth__error">{error}</p>}

        <button type="submit" className="auth__submit" disabled={submitting}>
          {submitting ? 'Criando conta…' : 'Criar conta'}
        </button>
      </form>

      <p className="auth__switch">
        Já tem conta? <Link to="/login">Entrar</Link>
      </p>
    </section>
  )
}
