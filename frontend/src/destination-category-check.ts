import { destinationCategoryLabel } from './destination-category.ts'

if (destinationCategoryLabel('CULTURE') !== 'Văn hóa') throw new Error('culture label failed')
if (destinationCategoryLabel('NATURE') !== 'Thiên nhiên') throw new Error('nature label failed')
if (destinationCategoryLabel('SIGHTSEEING') !== 'Tham quan') throw new Error('sightseeing label failed')
if (destinationCategoryLabel('FOOD') !== 'Ẩm thực') throw new Error('food label failed')
if (destinationCategoryLabel('SHOPPING') !== 'Mua sắm') throw new Error('shopping label failed')
if (destinationCategoryLabel('OTHER') !== 'OTHER') throw new Error('unknown category should stay as-is')
console.log('destination category check ok')
