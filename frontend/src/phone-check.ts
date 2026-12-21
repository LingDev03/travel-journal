import { telHref } from './phone.ts'

if (telHref('090 123 4567') !== 'tel:0901234567') throw new Error('spaced phone failed')
if (telHref('+84-901-234-567') !== 'tel:+84901234567') throw new Error('plus phone failed')
if (telHref('abc') !== '') throw new Error('empty phone failed')
console.log('phone check ok')
