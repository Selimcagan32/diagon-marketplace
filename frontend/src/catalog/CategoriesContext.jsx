import { useCallback, useEffect, useMemo, useState } from 'react'
import { api } from '../api/client'
import { CategoriesContext } from './useCategories'

// Tek kategori olup birden fazla ana kategorinin menüsünde görünenler: slug → menüsünde göründüğü ana kategoriler.
// Bunlar üst barda ayrıca listelenmez.
const SHARED_IN_MENUS = { ayakkabi: ['kadin', 'erkek'] }

// Menüde gösterilecek ağaç: paylaşılan kategoriler kökten çıkar, göründükleri kategorilerin altına eklenir.
function menuTree(tree) {
  const shared = tree.filter((node) => SHARED_IN_MENUS[node.slug])
  return tree
    .filter((node) => !SHARED_IN_MENUS[node.slug])
    .map((node) => {
      const extra = shared.filter((s) => SHARED_IN_MENUS[s.slug].includes(node.slug))
      return extra.length > 0 ? { ...node, children: [...node.children, ...extra] } : node
    })
}

// Kategori ağacını düz bir sözlüğe çevirir: her düğüm üst kategorisini bilir.
function index(tree) {
  const byId = new Map()
  const bySlug = new Map()
  const visit = (node, parentId) => {
    const entry = { ...node, parentId }
    byId.set(node.id, entry)
    bySlug.set(node.slug, entry)
    node.children.forEach((child) => visit(child, node.id))
  }
  tree.forEach((node) => visit(node, null))
  return { byId, bySlug }
}

// Kategoriler her sayfada (üst menü, kategori yolu) gerektiği için bir kez yüklenir.
export function CategoriesProvider({ children }) {
  const [state, setState] = useState({ status: 'loading', tree: [], error: null })

  const fetchTree = useCallback(() => {
    api
      .get('/categories')
      .then((tree) => setState({ status: 'ready', tree, error: null }))
      .catch((err) => setState({ status: 'error', tree: [], error: err.message }))
  }, [])

  useEffect(fetchTree, [fetchTree])

  const load = useCallback(() => {
    setState((s) => ({ ...s, status: 'loading', error: null }))
    fetchTree()
  }, [fetchTree])

  const value = useMemo(() => {
    const { byId, bySlug } = index(state.tree)
    // Kökten verilen kategoriye kadar olan yol: [Elektronik, Telefon]
    const pathOf = (id) => {
      const path = []
      for (let node = byId.get(id); node; node = byId.get(node.parentId)) path.unshift(node)
      return path
    }
    const menu = menuTree(state.tree)
    // Menüdeki alt kategoriler; paylaşılan kategoriler de dahil.
    const menuChildrenOf = (id) => menu.find((node) => node.id === id)?.children ?? byId.get(id)?.children ?? []
    return { ...state, byId, bySlug, pathOf, menu, menuChildrenOf, reload: load }
  }, [state, load])

  return <CategoriesContext.Provider value={value}>{children}</CategoriesContext.Provider>
}
