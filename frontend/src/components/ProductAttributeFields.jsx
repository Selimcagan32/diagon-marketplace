import { attributeKeyOptions } from '../utils/productAttributes'

const EMPTY_ROW = { key: '', value: '' }

// Ürün formunun marka ve özellik bölümü. Kitapta marka yerine yazar ve yayınevi sorulur;
// diğer özellikler listeden seçilir ki süzgeçlerde ve ürün sayfasında doğru adla görünsün.
export function ProductAttributeFields({ values, onChange, isBook }) {
  const set = (field) => (e) => onChange({ ...values, [field]: e.target.value })
  const setRow = (index, field, value) =>
    onChange({ ...values, rows: values.rows.map((row, i) => (i === index ? { ...row, [field]: value } : row)) })
  const removeRow = (index) => onChange({ ...values, rows: values.rows.filter((_, i) => i !== index) })
  const addRow = () => onChange({ ...values, rows: [...values.rows, EMPTY_ROW] })

  const textField = (name, label, placeholder) => (
    <div className="form-field">
      <label htmlFor={`product-${name}`}>{label}</label>
      <input id={`product-${name}`} value={values[name]} onChange={set(name)} maxLength={100} placeholder={placeholder} />
    </div>
  )

  return (
    <>
      <div className="form-grid">
        {isBook ? (
          <>
            {textField('yazar', 'Yazar', 'Sabahattin Ali')}
            {textField('yayinevi', 'Yayınevi', 'Yapı Kredi Yayınları')}
          </>
        ) : (
          textField('marka', 'Marka', 'Ürünün markası')
        )}
      </div>

      <fieldset className="attribute-rows">
        <legend>Diğer özellikler (isteğe bağlı)</legend>
        {values.rows.map((row, index) => {
          const used = values.rows.filter((_, i) => i !== index).map((r) => r.key)
          return (
            <div key={index} className="attribute-row">
              <div className="form-field">
                <label htmlFor={`attribute-${index}-key`}>Özellik</label>
                <select
                  id={`attribute-${index}-key`}
                  value={row.key}
                  onChange={(e) => setRow(index, 'key', e.target.value)}
                >
                  <option value="">Seçin</option>
                  {attributeKeyOptions(row.key, used).map((option) => (
                    <option key={option.key} value={option.key}>
                      {option.label}
                    </option>
                  ))}
                </select>
              </div>
              <div className="form-field">
                <label htmlFor={`attribute-${index}-value`}>Değer</label>
                <input
                  id={`attribute-${index}-value`}
                  value={row.value}
                  onChange={(e) => setRow(index, 'value', e.target.value)}
                  maxLength={100}
                />
              </div>
              <button type="button" className="button-link attribute-row-remove" onClick={() => removeRow(index)}>
                Kaldır
              </button>
            </div>
          )
        })}
        {values.rows.length < 29 && (
          <button type="button" className="button button-secondary" onClick={addRow}>
            Özellik ekle
          </button>
        )}
      </fieldset>
    </>
  )
}
