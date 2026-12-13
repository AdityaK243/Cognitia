import { Component, computed, inject } from '@angular/core';
import { ReaderStore } from '../../core/reader.store';
import { Source } from '../../core/models';
import { lineRange } from '../../core/format';

/** Sources grouped under the file they came from. */
interface FileGroup {
  file: string;
  sources: Source[]; // sorted by line number, like reading the file top to bottom
}

// Right pane, "Document" view: the cited passages (each chunk can span several lines),
// with the selected citation highlighted.
//
// For now it shows only the cited lines, because the backend has no endpoint
// to fetch a whole document yet. When GET /documents/{name} exists (Phase 3),
// this pane will show the full file with these lines highlighted inside it.
@Component({
  selector: 'app-document-pane',
  template: `
    @let entry = store.selected();

    @if (!entry || entry.status === 'loading') {
      <p class="placeholder">The passages behind each answer show up here.</p>
    } @else if (groups().length === 0) {
      <p class="placeholder">
        @switch (entry.status) {
          @case ('no-match') { Nothing to show: no passage matched this question. }
          @case ('error') { Nothing to show for a failed question. }
          @default { No passages yet. They appear once the backend returns sources with each answer. }
        }
      </p>
    } @else {
      @for (group of groups(); track group.file) {
        <article class="file">
          <h3>
            <svg viewBox="0 0 24 24" width="14" height="14" aria-hidden="true">
              <path d="M6 3h8l4 4v14H6z" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
            </svg>
            {{ group.file }}
          </h3>
          @for (source of group.sources; track source.id) {
            <button
              type="button"
              class="line"
              [class.on]="source.id === store.selectedSourceId()"
              (mouseenter)="store.selectSource(source.id)"
              (focus)="store.selectSource(source.id)"
              (click)="store.selectSource(source.id)"
            >
              <span class="num">{{ lineRange(source) }}</span>
              <span class="text">{{ source.text }}</span>
              <span class="tag">[{{ source.id }}]</span>
            </button>
          }
        </article>
      }
      <p class="note">Showing the cited lines. The full document view comes with document upload (Phase 3).</p>
    }
  `,
  styles: `
    :host {
      display: block;
    }

    .placeholder {
      color: var(--muted);
      font-size: 13px;
      margin: 24px 4px;
    }

    .file {
      margin-bottom: 18px;
    }

    h3 {
      display: flex;
      align-items: center;
      gap: 6px;
      margin: 0 0 6px 4px;
      font-size: 12px;
      font-weight: 500;
      color: var(--text-2);
    }

    .line {
      width: 100%;
      display: flex;
      gap: 10px;
      align-items: baseline;
      text-align: left;
      border: none;
      border-radius: 6px;
      background: transparent;
      padding: 6px 8px;
      line-height: 1.55;
      color: var(--text);
    }

    .line:hover {
      background: var(--surface);
    }

    /* The selected citation's line gets the teal highlight. */
    .line.on {
      background: var(--accent-tint);
    }

    .num {
      font-family: var(--font-mono);
      font-size: 11px;
      color: var(--muted);
      min-width: 40px; /* room for a range like "11–17" */
      text-align: right;
      flex-shrink: 0;
    }

    .text {
      flex: 1;
    }

    .tag {
      font-size: 11px;
      font-weight: 600;
      color: var(--accent);
    }

    .note {
      font-size: 12px;
      color: var(--muted);
      margin: 8px 4px 0;
    }
  `,
})
export class DocumentPane {
  protected readonly store = inject(ReaderStore);
  protected readonly lineRange = lineRange; // so the template can call it

  protected readonly groups = computed<FileGroup[]>(() => {
    const sources = this.store.selected()?.sources ?? [];
    const byFile = new Map<string, Source[]>();
    for (const source of sources) {
      const list = byFile.get(source.file) ?? [];
      list.push(source);
      byFile.set(source.file, list);
    }
    return [...byFile.entries()].map(([file, list]) => ({
      file,
      sources: [...list].sort((a, b) => a.line - b.line),
    }));
  });
}
