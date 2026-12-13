import { useEffect, useState } from 'react'
import * as adminApi from '../../api/admin.js'
import { apiErrorMessage } from '../../utils/apiError.js'
import './Admin.css'

const EMPTY_FORM = { name: '', description: '', active: true }

export default function Categories() {
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, error: null })
  const [form, setForm] = useState(EMPTY_FORM)
  const [editingId, setEditingId] = useState(null)
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState(null)
  const [notice, setNotice] = useState(null)

  const loading = result.key !== reloadKey

  useEffect(() => {
    let active = true
    const key = reloadKey

    adminApi
      .listCategories()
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
            error: apiErrorMessage(error, 'Não foi possível carregar as categorias.'),
          })
        }
      })

    return () => {
      active = false
    }
  }, [reloadKey])

  function handleChange(event) {
    const { name, value, type, checked } = event.target
    setForm((current) => ({ ...current, [name]: type === 'checkbox' ? checked : value }))
  }

  function resetForm() {
    setForm(EMPTY_FORM)
    setEditingId(null)
    setFormError(null)
  }

  function startEdit(category) {
    setEditingId(category.id)
    setForm({
      name: category.name,
      description: category.description ?? '',
      active: category.active,
    })
    setFormError(null)
    setNotice(null)
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setSaving(true)
    setFormError(null)
    setNotice(null)

    try {
      if (editingId) {
        await adminApi.updateCategory(editingId, form)
        setNotice('Categoria atualizada.')
      } else {
        await adminApi.createCategory(form)
        setNotice('Categoria criada.')
      }
      resetForm()
      setReloadKey((key) => key + 1)
    } catch (error) {
      setFormError(apiErrorMessage(error, 'Não foi possível salvar a categoria.'))
    } finally {
      setSaving(false)
    }
  }

  async function handleDelete(category) {
    if (!window.confirm(`Excluir a categoria "${category.name}"?`)) {
      return
    }
    setFormError(null)
    setNotice(null)
    try {
      await adminApi.deleteCategory(category.id)
      if (editingId === category.id) {
        resetForm()
      }
      setNotice('Categoria excluída.')
      setReloadKey((key) => key + 1)
    } catch (error) {
      setFormError(apiErrorMessage(error, 'Não foi possível excluir a categoria.'))
    }
  }

  return (
    <div className="admin__section">
      <div className="admin__toolbar">
        <div>
          <h2>Categorias</h2>
          <p className="admin__muted">Organize o catálogo. O slug é mantido estável após a criação.</p>
        </div>
      </div>

      {notice && <p className="admin__success">{notice}</p>}

      <div className="admin__split admin__split--editor">
        <div className="admin__card">
          {loading ? (
            <p className="admin__feedback">Carregando categorias…</p>
          ) : result.error ? (
            <div className="admin__feedback">
              <p className="admin__error">{result.error}</p>
              <button type="button" onClick={() => setReloadKey((key) => key + 1)}>
                Tentar novamente
              </button>
            </div>
          ) : result.data.length === 0 ? (
            <p className="admin__feedback">Nenhuma categoria cadastrada.</p>
          ) : (
            <table className="admin__table">
              <thead>
                <tr>
                  <th>Nome</th>
                  <th>Slug</th>
                  <th>Status</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {result.data.map((category) => (
                  <tr key={category.id}>
                    <td>
                      <strong>{category.name}</strong>
                      {category.description && <small className="admin__block">{category.description}</small>}
                    </td>
                    <td>{category.slug}</td>
                    <td>
                      <span className={`admin__badge ${category.active ? 'admin__badge--paid' : 'admin__badge--cancelled'}`}>
                        {category.active ? 'ativa' : 'inativa'}
                      </span>
                    </td>
                    <td className="admin__actions">
                      <button type="button" onClick={() => startEdit(category)}>
                        Editar
                      </button>
                      <button type="button" className="danger" onClick={() => handleDelete(category)}>
                        Excluir
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>

        <aside className="admin__card admin__editor">
          <div className="admin__editor-header">
            <h3>{editingId ? 'Editar categoria' : 'Nova categoria'}</h3>
            {editingId && (
              <button type="button" className="admin__link" onClick={resetForm}>
                Cancelar
              </button>
            )}
          </div>

          <form className="admin__form" onSubmit={handleSubmit}>
            <label>
              Nome
              <input name="name" value={form.name} onChange={handleChange} maxLength={100} required />
            </label>
            <label>
              Descrição
              <textarea
                name="description"
                value={form.description}
                onChange={handleChange}
                maxLength={500}
                rows={3}
              />
            </label>
            <label className="admin__check">
              <input name="active" type="checkbox" checked={form.active} onChange={handleChange} />
              Ativa no catálogo
            </label>

            {formError && <p className="admin__error">{formError}</p>}

            <button type="submit" className="admin__primary" disabled={saving}>
              {saving ? 'Salvando…' : editingId ? 'Salvar alterações' : 'Criar categoria'}
            </button>
          </form>
        </aside>
      </div>
    </div>
  )
}
