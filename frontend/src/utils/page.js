// Adresteki ?sayfa= değerini (1'den başlar) 0'dan başlayan sayfa numarasına çevirir.
export function pageFromParams(params) {
  return Math.max(0, Number.parseInt(params.get('sayfa') ?? '1', 10) - 1 || 0)
}
