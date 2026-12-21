import { parseInline, parseMarkdown } from './markdown'

export function MarkdownView({ text }: { text: string }) {
  return <div className="markdown-view">{parseMarkdown(text).map((block, index) => {
    if (block.type === 'heading') {
      const Tag = (`h${block.level + 3}` as 'h4' | 'h5' | 'h6')
      return <Tag key={index}>{renderInline(block.text)}</Tag>
    }
    if (block.type === 'list') {
      const List = block.ordered ? 'ol' : 'ul'
      return <List key={index}>{block.items.map((item, itemIndex) => <li key={itemIndex}>{renderInline(item)}</li>)}</List>
    }
    return <p key={index}>{renderInline(block.text)}</p>
  })}</div>
}

function renderInline(text: string) {
  return parseInline(text).map((node, index) => {
    if (node.type === 'strong') return <strong key={index}>{node.text}</strong>
    if (node.type === 'em') return <em key={index}>{node.text}</em>
    if (node.type === 'code') return <code key={index}>{node.text}</code>
    if (node.type === 'link') return <a key={index} href={node.href} target="_blank" rel="noopener noreferrer">{node.text}</a>
    return <span key={index}>{node.text}</span>
  })
}
