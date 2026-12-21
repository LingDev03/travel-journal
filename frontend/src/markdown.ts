export type MarkdownBlock =
  | { type: 'heading'; level: 1 | 2 | 3; text: string }
  | { type: 'paragraph'; text: string }
  | { type: 'list'; ordered: boolean; items: string[] }

export type MarkdownInline =
  | { type: 'text'; text: string }
  | { type: 'strong'; text: string }
  | { type: 'em'; text: string }
  | { type: 'code'; text: string }
  | { type: 'link'; text: string; href: string }

export function parseMarkdown(source: string): MarkdownBlock[] {
  const lines = source.replace(/\r\n/g, '\n').split('\n')
  const blocks: MarkdownBlock[] = []
  for (let i = 0; i < lines.length; ) {
    const line = lines[i]
    if (!line.trim()) { i++; continue }
    const heading = /^(#{1,3})\s+(.+)$/.exec(line)
    if (heading) { blocks.push({ type: 'heading', level: heading[1].length as 1 | 2 | 3, text: heading[2] }); i++; continue }
    if (/^[-*]\s+/.test(line) || /^\d+\.\s+/.test(line)) {
      const ordered = /^\d+\.\s+/.test(line)
      const items: string[] = []
      while (i < lines.length && (ordered ? /^\d+\.\s+/.test(lines[i]) : /^[-*]\s+/.test(lines[i]))) {
        items.push(lines[i].replace(ordered ? /^\d+\.\s+/ : /^[-*]\s+/, ''))
        i++
      }
      blocks.push({ type: 'list', ordered, items })
      continue
    }
    const paragraph = [line.trim()]
    i++
    while (i < lines.length && lines[i].trim() && !/^(#{1,3}\s+|[-*]\s+|\d+\.\s+)/.test(lines[i])) {
      paragraph.push(lines[i].trim())
      i++
    }
    blocks.push({ type: 'paragraph', text: paragraph.join(' ') })
  }
  return blocks
}

export function parseInline(text: string): MarkdownInline[] {
  const nodes: MarkdownInline[] = []
  const pattern = /(\*\*[^*]+\*\*|__[^_]+__|\*[^*]+\*|_[^_]+_|`[^`]+`|\[[^\]]+\]\([^)]+\))/g
  let last = 0
  for (const match of text.matchAll(pattern)) {
    const index = match.index ?? 0
    if (index > last) nodes.push({ type: 'text', text: text.slice(last, index) })
    const token = match[0]
    if (token.startsWith('**') || token.startsWith('__')) nodes.push({ type: 'strong', text: token.slice(2, -2) })
    else if (token.startsWith('`')) nodes.push({ type: 'code', text: token.slice(1, -1) })
    else if (token.startsWith('[')) {
      const link = /^\[([^\]]+)\]\(([^)]+)\)$/.exec(token)
      const href = link?.[2].trim() ?? ''
      nodes.push(link && /^https?:\/\//i.test(href) ? { type: 'link', text: link[1], href } : { type: 'text', text: link?.[1] ?? token })
    } else nodes.push({ type: 'em', text: token.slice(1, -1) })
    last = index + token.length
  }
  if (last < text.length) nodes.push({ type: 'text', text: text.slice(last) })
  return nodes
}
