import { Link } from 'react-router'

// Emaye sokak levhası: lacivert zemin, içte beyaz ince çerçeve, dar harfler.
// Yön bulmada kullanılır: kategori yolu, kategori başlıkları, ana sayfa panosu.
export function Plate({ to, size = 'md', current = false, children, className = '', ...rest }) {
  const classes = ['plate', `plate-${size}`, current && 'plate-current', className].filter(Boolean).join(' ')
  if (to && !current) {
    return (
      <Link to={to} className={classes} {...rest}>
        {children}
      </Link>
    )
  }
  return (
    <span className={classes} aria-current={current ? 'page' : undefined} {...rest}>
      {children}
    </span>
  )
}
