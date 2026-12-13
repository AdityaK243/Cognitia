import { Component, inject } from '@angular/core';
import { ReaderStore } from '../../core/reader.store';
import { TrailEntry } from '../../core/models';

// The research trail: past questions as standalone cards (not a chat thread).
// Clicking a card reopens that question in the Reader.
@Component({
  selector: 'app-trail',
  template: `
    <div class="head">
      <h2>Research trail</h2>
      @if (store.entries().length > 0) {
        <button type="button" class="clear" (click)="store.clearTrail()" [disabled]="store.busy()">
          Clear
        </button>
      }
    </div>

    @if (store.entries().length === 0) {
      <p class="empty">Questions you ask appear here, so you can come back to them.</p>
    } @else {
      <ul>
        <!-- track tells Angular which item is which, so it only re-renders cards that changed. -->
        @for (entry of store.entries(); track entry.id) {
          <li>
            <button
              type="button"
              class="card"
              [class.on]="entry.id === store.selectedId()"
              [attr.aria-current]="entry.id === store.selectedId() ? 'true' : null"
              (click)="store.select(entry.id)"
            >
              <span class="question">{{ entry.question }}</span>
              <span class="meta" [class.warn]="entry.status === 'error'">{{ metaFor(entry) }}</span>
            </button>
          </li>
        }
      </ul>
    }
  `,
  styles: `
    :host {
      display: block;
      padding: 14px 10px;
    }

    .head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin: 0 6px 10px;
    }

    h2 {
      margin: 0;
      font-size: 12px;
      font-weight: 500;
      color: var(--muted);
    }

    .clear {
      border: none;
      background: transparent;
      font-size: 12px;
      color: var(--muted);
      padding: 2px 4px;
    }

    .clear:hover:not(:disabled) {
      color: var(--accent);
    }

    .empty {
      margin: 0 6px;
      font-size: 12px;
      color: var(--muted);
    }

    ul {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      gap: 4px;
    }

    .card {
      width: 100%;
      text-align: left;
      border: 1px solid transparent;
      border-radius: var(--radius);
      background: transparent;
      padding: 9px 10px;
      display: grid;
      gap: 3px;
    }

    .card:hover {
      background: var(--bg);
      border-color: var(--border);
    }

    .card.on {
      background: var(--accent-tint);
      border-color: transparent;
    }

    .question {
      font-size: 13px;
      line-height: 1.35;
      color: var(--text);
    }

    .meta {
      font-size: 11px;
      color: var(--muted);
    }

    .meta.warn {
      color: var(--danger);
    }
  `,
})
export class Trail {
  protected readonly store = inject(ReaderStore);

  /** The small grey line under each question. */
  protected metaFor(entry: TrailEntry): string {
    switch (entry.status) {
      case 'loading':
        return 'Answering…';
      case 'error':
        return 'Failed, open to retry';
      case 'no-match':
        return 'No match';
      case 'answered': {
        const top = entry.sources?.[0];
        // With sources: "spring.txt · 0.89". Without (today's backend): just "Answered".
        return top ? `${top.file} · ${top.score.toFixed(2)}` : 'Answered';
      }
    }
  }
}
