import { Component, inject } from '@angular/core';
import { ReaderStore } from '../../core/reader.store';
import { Trail } from '../trail/trail';
import { Answer } from './answer';
import { DocumentPane } from './document-pane';
import { Constellation } from './constellation';

// The Reader page: three columns.
//   left   = research trail (past questions)
//   middle = the selected answer and its evidence
//   right  = Document or Map, switched by the segmented control
@Component({
  selector: 'app-reader-page',
  imports: [Trail, Answer, DocumentPane, Constellation],
  template: `
    <app-trail class="col trail" />

    <section class="col answer" aria-label="Answer">
      <app-answer />
    </section>

    <section class="col pane" aria-label="Evidence view">
      <div class="pane-head">
        <span class="pane-title">
          {{ store.paneView() === 'document' ? 'Cited passages' : 'How it found this' }}
        </span>
        <!-- Segmented control: two buttons, one pressed. aria-pressed tells screen readers which. -->
        <div class="segmented" role="group" aria-label="Right pane view">
          <button
            type="button"
            [class.on]="store.paneView() === 'document'"
            [attr.aria-pressed]="store.paneView() === 'document'"
            (click)="store.setPaneView('document')"
          >Document</button>
          <button
            type="button"
            [class.on]="store.paneView() === 'map'"
            [attr.aria-pressed]="store.paneView() === 'map'"
            (click)="store.setPaneView('map')"
          >Map</button>
        </div>
      </div>

      @if (store.paneView() === 'document') {
        <app-document-pane />
      } @else {
        <app-constellation />
      }
    </section>
  `,
  styles: `
    /* Three columns; the trail is fixed width, the other two share the rest. */
    :host {
      display: grid;
      grid-template-columns: 240px minmax(0, 1fr) minmax(0, 1fr);
      height: 100%;
    }

    /* Each column scrolls on its own. */
    .col {
      min-height: 0;
      overflow-y: auto;
    }

    .trail {
      border-right: 1px solid var(--border);
      background: var(--surface);
    }

    .answer {
      border-right: 1px solid var(--border);
      padding: 24px 28px;
    }

    .pane {
      padding: 16px 20px;
    }

    .pane-head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 12px;
    }

    .pane-title {
      font-size: 12px;
      color: var(--text-2);
    }

    .segmented {
      display: flex;
      border: 1px solid var(--border);
      border-radius: var(--radius);
      overflow: hidden;
    }

    .segmented button {
      border: none;
      background: transparent;
      padding: 4px 12px;
      font-size: 12px;
      color: var(--text-2);
    }

    .segmented button.on {
      background: var(--accent-tint);
      color: var(--accent);
    }

    /* Narrow screens: stack the columns instead of squeezing them. */
    @media (max-width: 900px) {
      :host {
        grid-template-columns: 1fr;
        height: auto;
      }
      .trail,
      .answer {
        border-right: none;
        border-bottom: 1px solid var(--border);
      }
      .trail {
        max-height: 200px;
      }
    }
  `,
})
export class ReaderPage {
  protected readonly store = inject(ReaderStore);
}
