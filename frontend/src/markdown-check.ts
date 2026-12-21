import { parseInline, parseMarkdown } from './markdown.ts'

const blocks = parseMarkdown('Quần thể cung điện.\n\n- **Huế**\n- sông Hương\n\nXem [bản đồ](https://example.com) và [xấu](javascript:alert(1)).')
const inline = parseInline('Xem [bản đồ](https://example.com) và [xấu](javascript:alert(1)).')
if (blocks[0]?.type !== 'paragraph' || blocks[1]?.type !== 'list' || blocks[1].items[0] !== '**Huế**') throw new Error('block parse failed')
if (inline[1]?.type !== 'link' || inline[1].href !== 'https://example.com') throw new Error('safe link failed')
if (inline.some(node => node.type === 'link' && node.href.startsWith('javascript:'))) throw new Error('unsafe link leaked')
console.log('markdown check ok')
