import { useEffect, useRef } from 'react';
import { java } from '@codemirror/lang-java';
import { HighlightStyle, syntaxHighlighting } from '@codemirror/language';
import { Compartment, EditorState } from '@codemirror/state';
import { EditorView, lineNumbers } from '@codemirror/view';
import { tags } from '@lezer/highlight';
import { minimalSetup } from 'codemirror';

const editorTheme = EditorView.theme({
  '&': { minHeight: '240px', backgroundColor: 'var(--inset)', color: 'var(--text)' },
  '.cm-scroller': { fontFamily: 'var(--mono)' },
  '.cm-content': { padding: '16px 4px', fontSize: '0.875rem', lineHeight: '1.65' },
  '.cm-gutters': { backgroundColor: 'var(--inset)', color: 'var(--muted)', borderRight: '1px solid var(--border)' },
  '.cm-lineNumbers .cm-gutterElement': { paddingLeft: '10px', paddingRight: '10px' },
  '&.cm-focused': { outline: '2px solid var(--accent)', outlineOffset: '-2px' },
}, { dark: true });

const javaHighlight = HighlightStyle.define([
  { tag: [tags.keyword, tags.modifier], color: 'var(--info)' },
  { tag: [tags.string, tags.special(tags.string)], color: 'var(--accent)' },
  { tag: [tags.number, tags.bool, tags.typeName], color: 'var(--warning)' },
  { tag: tags.comment, color: 'var(--muted)' },
]);

export default function JavaEditor({ initialCode, onChange, readOnly }: {
  initialCode: string;
  onChange: (code: string) => void;
  readOnly: boolean;
}) {
  const container = useRef<HTMLDivElement>(null);
  const view = useRef<EditorView>(null);
  const editing = useRef(new Compartment());

  useEffect(() => {
    if (!container.current) return;
    const editor = new EditorView({
      parent: container.current,
      state: EditorState.create({
        doc: initialCode,
        extensions: [
          minimalSetup,
          java(),
          lineNumbers(),
          editorTheme,
          syntaxHighlighting(javaHighlight),
          editing.current.of([]),
          EditorView.contentAttributes.of({ 'aria-label': 'Java source code', spellcheck: 'false' }),
          EditorView.updateListener.of(update => {
            if (update.docChanged) onChange(update.state.doc.toString());
          }),
        ],
      }),
    });
    view.current = editor;
    return () => {
      view.current = null;
      editor.destroy();
    };
  }, [initialCode, onChange]);

  useEffect(() => {
    view.current?.dispatch({ effects: editing.current.reconfigure([
      EditorState.readOnly.of(readOnly),
      EditorView.editable.of(!readOnly),
    ]) });
  }, [initialCode, onChange, readOnly]);

  return <div className="editor" ref={container} />;
}
