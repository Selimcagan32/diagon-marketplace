// Satıcının girebildiği görsel adresleri: sitedeki görseller ve izin verilen görsel siteleri.
// Backend'deki ImageUrl kuralıyla aynı olmalıdır.
const IMAGE_URL =
  /^(?!.*\.\.)(\/images\/[A-Za-z0-9._/-]+|https:\/\/(images\.unsplash\.com|upload\.wikimedia\.org)\/\S+)$/

export const IMAGE_URL_HINT = 'Sitedeki bir görsel (/images/…), images.unsplash.com ya da upload.wikimedia.org adresi.'

export const isAllowedImageUrl = (url) => IMAGE_URL.test(url)
