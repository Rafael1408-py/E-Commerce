import { useEffect, useState } from 'react'
import { useAuth } from '../context/AuthContext.jsx'
import * as userApi from '../api/user.js'
import './AuthPages.css'

const EMPTY_ADDRESS = {
  label: '',
  street: '',
  number: '',
  complement: '',
  district: '',
  city: '',
  state: '',
  zipCode: '',
  isDefault: false,
}

export default function Profile() {
  const { user, updateUser } = useAuth()

  const [profile, setProfile] = useState({ name: user?.name ?? '', email: user?.email ?? '' })
  const [profileMessage, setProfileMessage] = useState(null)
  const [profileError, setProfileError] = useState(null)
  const [savingProfile, setSavingProfile] = useState(false)

  const [password, setPassword] = useState({ currentPassword: '', newPassword: '' })
  const [passwordMessage, setPasswordMessage] = useState(null)
  const [passwordError, setPasswordError] = useState(null)
  const [savingPassword, setSavingPassword] = useState(false)

  const [addresses, setAddresses] = useState([])
  const [addressForm, setAddressForm] = useState(EMPTY_ADDRESS)
  const [addressError, setAddressError] = useState(null)
  const [savingAddress, setSavingAddress] = useState(false)
  const [loadingAddresses, setLoadingAddresses] = useState(true)

  useEffect(() => {
    userApi
      .getProfile()
      .then((data) => {
        setProfile({ name: data.name, email: data.email })
        updateUser(data)
      })
      .catch(() => {})

    userApi
      .listAddresses()
      .then(setAddresses)
      .catch(() => {})
      .finally(() => setLoadingAddresses(false))
  }, [updateUser])

  async function handleProfileSubmit(event) {
    event.preventDefault()
    setProfileError(null)
    setProfileMessage(null)
    setSavingProfile(true)
    try {
      const updated = await userApi.updateProfile(profile)
      updateUser(updated)
      setProfileMessage('Dados atualizados com sucesso.')
    } catch (err) {
      setProfileError(err.response?.data?.detail ?? 'Não foi possível salvar seus dados.')
    } finally {
      setSavingProfile(false)
    }
  }

  async function handlePasswordSubmit(event) {
    event.preventDefault()
    setPasswordError(null)
    setPasswordMessage(null)
    setSavingPassword(true)
    try {
      await userApi.changePassword(password.currentPassword, password.newPassword)
      setPassword({ currentPassword: '', newPassword: '' })
      setPasswordMessage('Senha alterada com sucesso.')
    } catch (err) {
      setPasswordError(err.response?.data?.detail ?? 'Não foi possível alterar a senha.')
    } finally {
      setSavingPassword(false)
    }
  }

  function handleAddressChange(event) {
    const { name, value, type, checked } = event.target
    setAddressForm((current) => ({
      ...current,
      [name]: type === 'checkbox' ? checked : value,
    }))
  }

  async function handleAddressSubmit(event) {
    event.preventDefault()
    setAddressError(null)
    setSavingAddress(true)
    try {
      const created = await userApi.addAddress(addressForm)
      setAddresses((current) => [created, ...current])
      setAddressForm(EMPTY_ADDRESS)
    } catch (err) {
      setAddressError(err.response?.data?.detail ?? 'Não foi possível salvar o endereço.')
    } finally {
      setSavingAddress(false)
    }
  }

  async function handleDeleteAddress(id) {
    await userApi.deleteAddress(id)
    setAddresses((current) => current.filter((address) => address.id !== id))
  }

  async function handleSetDefault(id) {
    await userApi.setDefaultAddress(id)
    setAddresses((current) => current.map((address) => ({ ...address, isDefault: address.id === id })))
  }

  return (
    <section className="profile">
      <h1>Meu perfil</h1>
      <p className="auth__hint">Gerencie seus dados, sua senha e seus endereços de entrega.</p>

      <div className="profile__grid">
        <div className="profile__section">
          <h2>Dados pessoais</h2>
          <form className="auth__form" onSubmit={handleProfileSubmit}>
            <label className="auth__field">
              Nome
              <input
                type="text"
                name="name"
                value={profile.name}
                onChange={(event) => setProfile((p) => ({ ...p, name: event.target.value }))}
                required
              />
            </label>
            <label className="auth__field">
              E-mail
              <input
                type="email"
                name="email"
                value={profile.email}
                onChange={(event) => setProfile((p) => ({ ...p, email: event.target.value }))}
                required
              />
            </label>
            {profileError && <p className="auth__error">{profileError}</p>}
            {profileMessage && <p className="auth__success">{profileMessage}</p>}
            <button type="submit" className="auth__submit" disabled={savingProfile}>
              {savingProfile ? 'Salvando…' : 'Salvar dados'}
            </button>
          </form>
        </div>

        <div className="profile__section">
          <h2>Alterar senha</h2>
          <form className="auth__form" onSubmit={handlePasswordSubmit}>
            <label className="auth__field">
              Senha atual
              <input
                type="password"
                autoComplete="current-password"
                value={password.currentPassword}
                onChange={(event) =>
                  setPassword((p) => ({ ...p, currentPassword: event.target.value }))
                }
                required
              />
            </label>
            <label className="auth__field">
              Nova senha
              <input
                type="password"
                autoComplete="new-password"
                minLength={6}
                value={password.newPassword}
                onChange={(event) => setPassword((p) => ({ ...p, newPassword: event.target.value }))}
                required
              />
            </label>
            {passwordError && <p className="auth__error">{passwordError}</p>}
            {passwordMessage && <p className="auth__success">{passwordMessage}</p>}
            <button type="submit" className="auth__submit" disabled={savingPassword}>
              {savingPassword ? 'Alterando…' : 'Alterar senha'}
            </button>
          </form>
        </div>
      </div>

      <div className="profile__section profile__section--wide">
        <h2>Endereços</h2>

        {loadingAddresses ? (
          <p>Carregando endereços…</p>
        ) : addresses.length === 0 ? (
          <p className="auth__hint">Nenhum endereço cadastrado ainda.</p>
        ) : (
          <ul className="profile__addresses">
            {addresses.map((address) => (
              <li key={address.id} className="profile__address">
                <div>
                  <strong>{address.label}</strong>
                  {address.isDefault && <span className="profile__badge">padrão</span>}
                  <p>
                    {address.street}, {address.number}
                    {address.complement ? ` — ${address.complement}` : ''}
                    <br />
                    {address.district} · {address.city}/{address.state} · CEP {address.zipCode}
                  </p>
                </div>
                <div className="profile__address-actions">
                  {!address.isDefault && (
                    <button type="button" onClick={() => handleSetDefault(address.id)}>
                      Tornar padrão
                    </button>
                  )}
                  <button type="button" className="danger" onClick={() => handleDeleteAddress(address.id)}>
                    Remover
                  </button>
                </div>
              </li>
            ))}
          </ul>
        )}

        <h3>Adicionar endereço</h3>
        <form className="auth__form profile__address-form" onSubmit={handleAddressSubmit}>
          <label className="auth__field">
            Rótulo
            <input name="label" value={addressForm.label} onChange={handleAddressChange} placeholder="Casa, Trabalho…" required />
          </label>
          <label className="auth__field">
            Logradouro
            <input name="street" value={addressForm.street} onChange={handleAddressChange} required />
          </label>
          <label className="auth__field">
            Número
            <input name="number" value={addressForm.number} onChange={handleAddressChange} required />
          </label>
          <label className="auth__field">
            Complemento
            <input name="complement" value={addressForm.complement} onChange={handleAddressChange} />
          </label>
          <label className="auth__field">
            Bairro
            <input name="district" value={addressForm.district} onChange={handleAddressChange} required />
          </label>
          <label className="auth__field">
            Cidade
            <input name="city" value={addressForm.city} onChange={handleAddressChange} required />
          </label>
          <label className="auth__field">
            Estado (UF)
            <input name="state" value={addressForm.state} onChange={handleAddressChange} maxLength={2} required />
          </label>
          <label className="auth__field">
            CEP
            <input name="zipCode" value={addressForm.zipCode} onChange={handleAddressChange} required />
          </label>
          <label className="profile__checkbox">
            <input
              type="checkbox"
              name="isDefault"
              checked={addressForm.isDefault}
              onChange={handleAddressChange}
            />
            Usar como endereço padrão
          </label>

          {addressError && <p className="auth__error">{addressError}</p>}

          <button type="submit" className="auth__submit" disabled={savingAddress}>
            {savingAddress ? 'Salvando…' : 'Adicionar endereço'}
          </button>
        </form>
      </div>
    </section>
  )
}
