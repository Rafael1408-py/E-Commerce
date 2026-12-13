import { useEffect, useState } from 'react'
import * as adminApi from '../../api/admin.js'
import { apiErrorMessage } from '../../utils/apiError.js'
import { formatDateTime } from '../../utils/orderStatus.js'
import './Admin.css'

const PAGE_SIZE = 15

function listKey(filters, page, reloadKey) {
  return `${filters.q}|${filters.role}|${filters.enabled}|${page}|${reloadKey}`
}

export default function Users() {
  const [filters, setFilters] = useState({ q: '', role: '', enabled: '' })
  const [page, setPage] = useState(0)
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, error: null })
  const [busyId, setBusyId] = useState(null)
  const [actionError, setActionError] = useState(null)
  const [notice, setNotice] = useState(null)

  const requestKey = listKey(filters, page, reloadKey)
  const loading = result.key !== requestKey

  useEffect(() => {
    let active = true
    const key = listKey(filters, page, reloadKey)

    adminApi
      .listUsers({
        q: filters.q || undefined,
        role: filters.role || undefined,
        enabled: filters.enabled === '' ? undefined : filters.enabled,
        page,
        size: PAGE_SIZE,
      })
      .then((data) => {
        if (active) {
          setResult({ key, data, error: null })
        }
      })
      .catch((error) => {
        if (active) {
          setResult({
            key,
            data: null,
            error: apiErrorMessage(error, 'Não foi possível carregar os usuários.'),
          })
        }
      })

    return () => {
      active = false
    }
  }, [filters, page, reloadKey])

  function updateFilter(name, value) {
    setFilters((current) => ({ ...current, [name]: value }))
    setPage(0)
  }

  function handleSearch(event) {
    event.preventDefault()
    const value = new FormData(event.currentTarget).get('q')
    updateFilter('q', typeof value === 'string' ? value.trim() : '')
  }

  function replaceUser(updated) {
    setResult((current) =>
      current.data
        ? {
            ...current,
            data: {
              ...current.data,
              content: current.data.content.map((user) => (user.id === updated.id ? updated : user)),
            },
          }
        : current,
    )
  }

  async function handleUpdate(user, payload, message) {
    setBusyId(user.id)
    setActionError(null)
    setNotice(null)
    try {
      const updated = await adminApi.updateUser(user.id, payload)
      replaceUser(updated)
      setNotice(message)
    } catch (error) {
      setActionError(apiErrorMessage(error, 'Não foi possível atualizar o usuário.'))
    } finally {
      setBusyId(null)
    }
  }

  return (
    <div className="admin__section">
      <div className="admin__toolbar">
        <div>
          <h2>Usuários</h2>
          <p className="admin__muted">Promova administradores ou bloqueie o acesso de uma conta.</p>
        </div>
      </div>

      <div className="admin__filters">
        <form className="admin__search" onSubmit={handleSearch} role="search">
          <input
            key={filters.q}
            name="q"
            type="search"
            placeholder="Nome ou e-mail"
            defaultValue={filters.q}
          />
          <button type="submit">Buscar</button>
        </form>

        <select value={filters.role} onChange={(event) => updateFilter('role', event.target.value)} aria-label="Filtrar por papel">
          <option value="">Todos os papéis</option>
          <option value="ADMIN">Administradores</option>
          <option value="CUSTOMER">Clientes</option>
        </select>

        <select
          value={filters.enabled}
          onChange={(event) => updateFilter('enabled', event.target.value)}
          aria-label="Filtrar por status"
        >
          <option value="">Todos os status</option>
          <option value="true">Ativos</option>
          <option value="false">Bloqueados</option>
        </select>
      </div>

      {notice && <p className="admin__success">{notice}</p>}
      {actionError && <p className="admin__error">{actionError}</p>}

      <div className="admin__card">
        {loading ? (
          <p className="admin__feedback">Carregando usuários…</p>
        ) : result.error ? (
          <div className="admin__feedback">
            <p className="admin__error">{result.error}</p>
            <button type="button" onClick={() => setReloadKey((key) => key + 1)}>
              Tentar novamente
            </button>
          </div>
        ) : result.data.content.length === 0 ? (
          <p className="admin__feedback">Nenhum usuário encontrado.</p>
        ) : (
          <>
            <table className="admin__table">
              <thead>
                <tr>
                  <th>Usuário</th>
                  <th>Papel</th>
                  <th>Status</th>
                  <th>Criado em</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {result.data.content.map((user) => (
                  <tr key={user.id}>
                    <td>
                      <strong>{user.name}</strong>
                      <small className="admin__block">{user.email}</small>
                    </td>
                    <td>
                      <select
                        value={user.role}
                        disabled={busyId === user.id}
                        onChange={(event) =>
                          handleUpdate(user, { role: event.target.value }, 'Papel atualizado.')
                        }
                        aria-label={`Papel de ${user.name}`}
                      >
                        <option value="CUSTOMER">Cliente</option>
                        <option value="ADMIN">Administrador</option>
                      </select>
                    </td>
                    <td>
                      <span className={`admin__badge ${user.enabled ? 'admin__badge--paid' : 'admin__badge--cancelled'}`}>
                        {user.enabled ? 'ativo' : 'bloqueado'}
                      </span>
                    </td>
                    <td>{formatDateTime(user.createdAt)}</td>
                    <td className="admin__actions">
                      <button
                        type="button"
                        disabled={busyId === user.id}
                        onClick={() =>
                          handleUpdate(
                            user,
                            { enabled: !user.enabled },
                            user.enabled ? 'Usuário bloqueado.' : 'Usuário reativado.',
                          )
                        }
                      >
                        {user.enabled ? 'Bloquear' : 'Reativar'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>

            {result.data.totalPages > 1 && (
              <nav className="admin__pagination" aria-label="Paginação de usuários">
                <button type="button" disabled={result.data.first} onClick={() => setPage((p) => p - 1)}>
                  Anterior
                </button>
                <span>
                  Página {result.data.page + 1} de {result.data.totalPages}
                </span>
                <button type="button" disabled={result.data.last} onClick={() => setPage((p) => p + 1)}>
                  Próxima
                </button>
              </nav>
            )}
          </>
        )}
      </div>
    </div>
  )
}
