import { Route, Routes } from 'react-router-dom'
import Layout from '../components/layout/Layout.jsx'
import Home from '../pages/Home.jsx'
import Catalog from '../pages/Catalog.jsx'
import ProductDetail from '../pages/ProductDetail.jsx'
import Cart from '../pages/Cart.jsx'
import Checkout from '../pages/Checkout.jsx'
import Orders from '../pages/Orders.jsx'
import OrderDetail from '../pages/OrderDetail.jsx'
import SystemStatus from '../pages/SystemStatus.jsx'
import Login from '../pages/Login.jsx'
import Register from '../pages/Register.jsx'
import Profile from '../pages/Profile.jsx'
import AdminLayout from '../pages/admin/AdminLayout.jsx'
import Dashboard from '../pages/admin/Dashboard.jsx'
import AdminOrders from '../pages/admin/Orders.jsx'
import Products from '../pages/admin/Products.jsx'
import Categories from '../pages/admin/Categories.jsx'
import Users from '../pages/admin/Users.jsx'
import ProtectedRoute from './ProtectedRoute.jsx'
import AdminRoute from './AdminRoute.jsx'

export default function AppRoutes() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<Home />} />
        <Route path="/catalogo" element={<Catalog />} />
        <Route path="/produtos/:slug" element={<ProductDetail />} />
        <Route path="/status" element={<SystemStatus />} />
        <Route path="/login" element={<Login />} />
        <Route path="/cadastro" element={<Register />} />

        <Route element={<ProtectedRoute />}>
          <Route path="/perfil" element={<Profile />} />
          <Route path="/carrinho" element={<Cart />} />
          <Route path="/checkout" element={<Checkout />} />
          <Route path="/pedidos" element={<Orders />} />
          <Route path="/pedidos/:id" element={<OrderDetail />} />
        </Route>

        <Route element={<AdminRoute />}>
          <Route path="/admin" element={<AdminLayout />}>
            <Route index element={<Dashboard />} />
            <Route path="pedidos" element={<AdminOrders />} />
            <Route path="produtos" element={<Products />} />
            <Route path="categorias" element={<Categories />} />
            <Route path="usuarios" element={<Users />} />
          </Route>
        </Route>
      </Route>
    </Routes>
  )
}
