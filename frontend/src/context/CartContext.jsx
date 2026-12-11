import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import * as cartApi from '../api/cart.js'
import { useAuth } from './AuthContext.jsx'
import { CartContext } from './cart-context.js'

const EMPTY_CART = {
  id: null,
  items: [],
  totalItems: 0,
  subtotal: 0,
  total: 0,
  updatedAt: null,
}

export function CartProvider({ children }) {
  const { isAuthenticated, user } = useAuth()
  const userId = isAuthenticated ? (user?.id ?? null) : null

  const [result, setResult] = useState({ userId: null, cart: EMPTY_CART, error: null })
  const [reloadKey, setReloadKey] = useState(0)
  const [pending, setPending] = useState(false)
  // Evita que uma leitura antiga sobrescreva uma alteração feita enquanto ela estava em voo.
  const requestIdRef = useRef(0)

  // O carrinho é carregado quando o usuário entra e recarregado sob demanda.
  useEffect(() => {
    if (!userId) {
      return undefined
    }

    const requestId = requestIdRef.current + 1
    requestIdRef.current = requestId
    let active = true

    cartApi
      .getCart()
      .then((cart) => {
        if (active && requestId === requestIdRef.current) {
          setResult({ userId, cart, error: null })
        }
      })
      .catch(() => {
        if (active && requestId === requestIdRef.current) {
          setResult({
            userId,
            cart: EMPTY_CART,
            error: 'Não foi possível carregar o carrinho.',
          })
        }
      })

    return () => {
      active = false
    }
  }, [userId, reloadKey])

  const cart = userId && result.userId === userId ? result.cart : EMPTY_CART
  const loading = Boolean(userId) && result.userId !== userId
  const error = userId && result.userId === userId ? result.error : null

  const applyCart = useCallback(
    (nextCart) => {
      if (!userId) {
        return
      }
      requestIdRef.current += 1
      setResult({ userId, cart: nextCart, error: null })
    },
    [userId],
  )

  const addItem = useCallback(
    async (productId, quantity = 1) => {
      setPending(true)
      try {
        const nextCart = await cartApi.addItem(productId, quantity)
        applyCart(nextCart)
        return nextCart
      } finally {
        setPending(false)
      }
    },
    [applyCart],
  )

  const updateItem = useCallback(
    async (itemId, quantity) => {
      setPending(true)
      try {
        const nextCart = await cartApi.updateItem(itemId, quantity)
        applyCart(nextCart)
        return nextCart
      } finally {
        setPending(false)
      }
    },
    [applyCart],
  )

  const removeItem = useCallback(
    async (itemId) => {
      setPending(true)
      try {
        const nextCart = await cartApi.removeItem(itemId)
        applyCart(nextCart)
        return nextCart
      } finally {
        setPending(false)
      }
    },
    [applyCart],
  )

  const clearCart = useCallback(async () => {
    setPending(true)
    try {
      const nextCart = await cartApi.clearCart()
      applyCart(nextCart)
      return nextCart
    } finally {
      setPending(false)
    }
  }, [applyCart])

  const refresh = useCallback(() => {
    setReloadKey((key) => key + 1)
  }, [])

  const value = useMemo(
    () => ({
      cart,
      loading,
      error,
      pending,
      addItem,
      updateItem,
      removeItem,
      clearCart,
      refresh,
    }),
    [cart, loading, error, pending, addItem, updateItem, removeItem, clearCart, refresh],
  )

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>
}
