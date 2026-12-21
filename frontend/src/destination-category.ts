export const DESTINATION_CATEGORIES = [
  { value: 'CULTURE', label: 'Văn hóa' },
  { value: 'NATURE', label: 'Thiên nhiên' },
  { value: 'SIGHTSEEING', label: 'Tham quan' },
  { value: 'FOOD', label: 'Ẩm thực' },
  { value: 'SHOPPING', label: 'Mua sắm' },
] as const

export function destinationCategoryLabel(value: string) {
  return DESTINATION_CATEGORIES.find(item => item.value === value)?.label ?? value
}
