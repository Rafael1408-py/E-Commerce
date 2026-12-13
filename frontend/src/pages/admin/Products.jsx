import { useEffect, useState } from 'react'
import * as adminApi from '../../api/admin.js'
import { apiErrorMessage } from '../../utils/apiError.js'
import './Admin.css'

const currency = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })
const PAGE_SIZE = 10

const EMPTY_FORM = {
  sku: '',
  name: '',
  description: '',
  price: '',
  stockOnHand: '',
  categoryId: '',
  active: true,
  featured: false,
}

function formFromProduct(product) {
  return {
    sku: product.sku,
    name: product.name,
    description: product.description ?? '',
    price: String(product.price),
    stockOnHand: String(product.stockOnHand),
    categoryId: product.category?.id ?? '',
    active: product.active,
    featured: product.featured,
  }
}

function listKey(filters, page, reloadKey) {
  return `${filters.q}|${filters.active}|${filters.category}|${page}|${reloadKey}`
}

export default function Products() {
  const [filters, setFilters] = useState({ q: '', active: '', category: '' })
  const [page, setPage] = useState(0)
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, error: null })
  const [categories, setCategories] = useState([])
  const [editor, setEditor] = useState(null)
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState(null)
  const [actionError, setActionError] = useState(null)
  const [notice, setNotice] = useState(null)
  const [imageFile, setImageFile] = useState(null)
  const [imageAlt, setImageAlt] = useState('')
  const [imageBusy, setImageBusy] = useState(false)
  const [imageError, setImageError] = useState(null)

  const requestKey = listKey(filters, page, reloadKey)
  const loading = result.key !== requestKey

  useEffect(() => {
    adminApi.listCategories().then(setCategories).catch(() => setCategories([]))
  }, [])

  useEffect(() => {
    let active = true
    const key = listKey(filters, page, reloadKey)

    adminApi
      .listProducts({
        q: filters.q || undefined,
        active: filters.active === '' ? undefined : filters.active,
        category: filters.category || undefined,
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
            error: apiErrorMessage(error, 'Não foi possível carregar os produtos.'),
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

  function openCreate() {
    setEditor({ id: null, form: { ...EMPTY_FORM }, images: [] })
    setFormError(null)
    setNotice(null)
    setImageError(null)
  }

  async function openEdit(id) {
    setActionError(null)
    try {
      const product = await adminApi.getProduct(id)
      setEditor({ id: product.id, form: formFromProduct(product), images: product.images })
      setFormError(null)
      setImageError(null)
    } catch (error) {
      setActionError(apiErrorMessage(error, 'Não foi possível carregar o produto.'))
    }
  }

  function closeEditor() {
    setEditor(null)
    setFormError(null)
    setImageError(null)
    setImageFile(null)
    setImageAlt('')
  }

  function handleFormChange(event) {
    const { name, value, type, checked } = event.target
    setEditor((current) => ({
      ...current,
      form: { ...current.form, [name]: type === 'checkbox' ? checked : value },
    }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setSaving(true)
    setFormError(null)
    setNotice(null)

    const payload = {
      sku: editor.form.sku,
      name: editor.form.name,
      description: editor.form.description,
      price: editor.form.price,
      stockOnHand: Number(editor.form.stockOnHand),
      categoryId: editor.form.categoryId,
      active: editor.form.active,
      featured: editor.form.featured,
    }

    try {
      const saved = editor.id
        ? await adminApi.updateProduct(editor.id, payload)
        : await adminApi.createProduct(payload)
      setEditor({ id: saved.id, form: formFromProduct(saved), images: saved.images })
      setNotice(editor.id ? 'Produto atualizado com sucesso.' : 'Produto criado com sucesso.')
      setReloadKey((key) => key + 1)
    } catch (error) {
      setFormError(apiErrorMessage(error, 'Não foi possível salvar o produto.'))
    } finally {
      setSaving(false)
    }
  }

  async function handleDelete(product) {
    if (!window.confirm(`Excluir o produto "${product.name}"?`)) {
      return
    }
    setActionError(null)
    setNotice(null)
    try {
      await adminApi.deleteProduct(product.id)
      if (editor?.id === product.id) {
        closeEditor()
      }
      setNotice('Produto excluído.')
      setReloadKey((key) => key + 1)
    } catch (error) {
      setActionError(apiErrorMessage(error, 'Não foi possível excluir o produto.'))
    }
  }

  async function reloadEditor(productId) {
    const product = await adminApi.getProduct(productId)
    setEditor({ id: product.id, form: formFromProduct(product), images: product.images })
    setReloadKey((key) => key + 1)
  }

  async function handleUpload(event) {
    event.preventDefault()
    const formElement = event.currentTarget
    setImageError(null)
    if (!imageFile) {
      setImageError('Selecione um arquivo de imagem.')
      return
    }
    setImageBusy(true)
    try {
      await adminApi.addProductImage(editor.id, imageFile, imageAlt.trim())
      await reloadEditor(editor.id)
      setImageFile(null)
      setImageAlt('')
      formElement.reset()
      setNotice('Imagem enviada.')
    } catch (error) {
      setImageError(apiErrorMessage(error, 'Não foi possível enviar a imagem.'))
    } finally {
      setImageBusy(false)
    }
  }

  async function handleRemoveImage(imageId) {
    setImageError(null)
    setImageBusy(true)
    try {
      await adminApi.deleteProductImage(editor.id, imageId)
      await reloadEditor(editor.id)
      setNotice('Imagem removida.')
    } catch (error) {
      setImageError(apiErrorMessage(error, 'Não foi possível remover a imagem.'))
    } finally {
      setImageBusy(false)
    }
  }

  return (
    <div className="admin__section">
      <div className="admin__toolbar">
        <div>
          <h2>Produtos</h2>
          <p className="admin__muted">Cadastro, estoque, imagens e destaque do catálogo.</p>
        </div>
        <button type="button" className="admin__primary" onClick={openCreate}>
          Novo produto
        </button>
      </div>

      <div className="admin__filters">
        <form className="admin__search" onSubmit={handleSearch} role="search">
          <input
            key={filters.q}
            name="q"
            type="search"
            placeholder="Nome, SKU ou descrição"
            defaultValue={filters.q}
          />
          <button type="submit">Buscar</button>
        </form>

        <select
          value={filters.category}
          onChange={(event) => updateFilter('category', event.target.value)}
          aria-label="Filtrar por categoria"
        >
          <option value="">Todas as categorias</option>
          {categories.map((category) => (
            <option key={category.id} value={category.slug}>
              {category.name}
            </option>
          ))}
        </select>

        <select
          value={filters.active}
          onChange={(event) => updateFilter('active', event.target.value)}
          aria-label="Filtrar por status"
        >
          <option value="">Todos os status</option>
          <option value="true">Ativos</option>
          <option value="false">Inativos</option>
        </select>
      </div>

      {notice && <p className="admin__success">{notice}</p>}
      {actionError && <p className="admin__error">{actionError}</p>}

      <div className={`admin__split${editor ? ' admin__split--editor' : ''}`}>
        <div className="admin__card">
          {loading ? (
            <p className="admin__feedback">Carregando produtos…</p>
          ) : result.error ? (
            <div className="admin__feedback">
              <p className="admin__error">{result.error}</p>
              <button type="button" onClick={() => setReloadKey((key) => key + 1)}>
                Tentar novamente
              </button>
            </div>
          ) : result.data.content.length === 0 ? (
            <p className="admin__feedback">Nenhum produto encontrado.</p>
          ) : (
            <>
              <table className="admin__table">
                <thead>
                  <tr>
                    <th>Produto</th>
                    <th>Categoria</th>
                    <th>Preço</th>
                    <th>Estoque</th>
                    <th>Status</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {result.data.content.map((product) => (
                    <tr key={product.id}>
                      <td>
                        <div className="admin__product-cell">
                          {product.imageUrl ? (
                            <img src={product.imageUrl} alt="" className="admin__thumb" />
                          ) : (
                            <span className="admin__thumb admin__thumb--empty" aria-hidden="true" />
                          )}
                          <div>
                            <strong>{product.name}</strong>
                            <small>{product.sku}</small>
                          </div>
                        </div>
                      </td>
                      <td>{product.categoryName}</td>
                      <td>{currency.format(product.price)}</td>
                      <td>{product.availableStock}</td>
                      <td>
                        <span className={`admin__badge ${product.active ? 'admin__badge--paid' : 'admin__badge--cancelled'}`}>
                          {product.active ? 'ativo' : 'inativo'}
                        </span>
                        {product.featured && <span className="admin__badge admin__badge--pending">destaque</span>}
                      </td>
                      <td className="admin__actions">
                        <button type="button" onClick={() => openEdit(product.id)}>
                          Editar
                        </button>
                        <button type="button" className="danger" onClick={() => handleDelete(product)}>
                          Excluir
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>

              {result.data.totalPages > 1 && (
                <nav className="admin__pagination" aria-label="Paginação de produtos">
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

        {editor && (
          <aside className="admin__card admin__editor">
            <div className="admin__editor-header">
              <h3>{editor.id ? 'Editar produto' : 'Novo produto'}</h3>
              <button type="button" className="admin__link" onClick={closeEditor}>
                Fechar
              </button>
            </div>

            <form className="admin__form" onSubmit={handleSubmit}>
              <label>
                SKU
                <input name="sku" value={editor.form.sku} onChange={handleFormChange} maxLength={60} required />
              </label>
              <label>
                Nome
                <input name="name" value={editor.form.name} onChange={handleFormChange} maxLength={150} required />
              </label>
              <label>
                Descrição
                <textarea
                  name="description"
                  value={editor.form.description}
                  onChange={handleFormChange}
                  maxLength={4000}
                  rows={3}
                />
              </label>
              <div className="admin__form-row">
                <label>
                  Preço
                  <input
                    name="price"
                    type="number"
                    min="0"
                    step="0.01"
                    value={editor.form.price}
                    onChange={handleFormChange}
                    required
                  />
                </label>
                <label>
                  Estoque
                  <input
                    name="stockOnHand"
                    type="number"
                    min="0"
                    step="1"
                    value={editor.form.stockOnHand}
                    onChange={handleFormChange}
                    required
                  />
                </label>
              </div>
              <label>
                Categoria
                <select name="categoryId" value={editor.form.categoryId} onChange={handleFormChange} required>
                  <option value="">Selecione</option>
                  {categories.map((category) => (
                    <option key={category.id} value={category.id}>
                      {category.name}
                    </option>
                  ))}
                </select>
              </label>
              <div className="admin__checks">
                <label>
                  <input
                    name="active"
                    type="checkbox"
                    checked={editor.form.active}
                    onChange={handleFormChange}
                  />
                  Ativo no catálogo
                </label>
                <label>
                  <input
                    name="featured"
                    type="checkbox"
                    checked={editor.form.featured}
                    onChange={handleFormChange}
                  />
                  Destaque na home
                </label>
              </div>

              {formError && <p className="admin__error">{formError}</p>}

              <button type="submit" className="admin__primary" disabled={saving}>
                {saving ? 'Salvando…' : editor.id ? 'Salvar alterações' : 'Criar produto'}
              </button>
            </form>

            <section className="admin__images">
              <h4>Imagens</h4>
              {!editor.id ? (
                <p className="admin__muted">Salve o produto antes de enviar imagens.</p>
              ) : (
                <>
                  {editor.images.length === 0 ? (
                    <p className="admin__muted">Nenhuma imagem enviada.</p>
                  ) : (
                    <ul className="admin__image-list">
                      {editor.images.map((image) => (
                        <li key={image.id}>
                          <img src={image.url} alt={image.altText ?? ''} className="admin__image" />
                          <button
                            type="button"
                            className="danger"
                            onClick={() => handleRemoveImage(image.id)}
                            disabled={imageBusy}
                          >
                            Remover
                          </button>
                        </li>
                      ))}
                    </ul>
                  )}

                  <form className="admin__image-form" onSubmit={handleUpload}>
                    <input
                      type="file"
                      accept="image/png,image/jpeg,image/gif"
                      onChange={(event) => setImageFile(event.target.files?.[0] ?? null)}
                    />
                    <input
                      type="text"
                      placeholder="Texto alternativo (opcional)"
                      value={imageAlt}
                      onChange={(event) => setImageAlt(event.target.value)}
                      maxLength={255}
                    />
                    <button type="submit" className="admin__secondary" disabled={imageBusy}>
                      {imageBusy ? 'Enviando…' : 'Enviar imagem'}
                    </button>
                  </form>
                  {imageError && <p className="admin__error">{imageError}</p>}
                </>
              )}
            </section>
          </aside>
        )}
      </div>
    </div>
  )
}
