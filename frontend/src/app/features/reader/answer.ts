import { Component, computed, inject } from '@angular/core';
import { ReaderStore } from '../../core/reader.store';
import { Source } from '../../core/models';
import { lineLabel } from '../../core/format';

/** A piece of answer text: plain text, or a citation chip like [2]. */
type Segment = { kind: 'text'; text: string } | { kind: 'cite'; source: Source };

// The middle column: one answer in one of five states
// (empty, loading, error, no match, answered). See docs/ui-design.md, section 5.
@Component({
  selector: 'app-answer',
  template: `
    @let entry = store.selected();

    @if (!entry) {
      <!-- Empty state: an invitation, with example questions that work on the current documents. -->
      <div class="intro">
        <h1>Ask anything about your documents</h1>
        <p>Cognitia answers only from your documents, and shows exactly where each answer came from.</p>
        <div class="examples">
          @for (example of examples; track example) {
            <button type="button" (click)="store.ask(example)" [disabled]="store.busy()">{{ example }}</button>
          }
        </div>
      </div>
    } @else {
      <p class="label">Question</p>
      <h1 class="question">{{ entry.question }}</h1>

      @switch (entry.status) {
        @case ('loading') {
          <div class="status" role="status">
            <span class="pulse" aria-hidden="true"></span>
            Searching your documents and writing the answer…
          </div>
        }

        @case ('error') {
          <div class="card error" role="alert">
            <strong>Couldn't answer this one</strong>
            <p>{{ entry.errorMessage }}</p>
            <button type="button" (click)="store.retry(entry.id)" [disabled]="store.busy()">Try again</button>
          </div>
        }

        @case ('no-match') {
          <!-- "I don't know" gets its own calm state, so it doesn't look like an error. -->
          <div class="card no-match">
            <strong>Not in your documents</strong>
            <p>
              No passage was similar enough to this question, so Cognitia didn't ask the model
              and won't guess. Try rephrasing, or add a document about this topic.
            </p>
          </div>
        }

        @case ('answered') {
          <p class="label">Answer</p>
          <p class="answer-text">
            @for (seg of segments(); track $index) {
              @if (seg.kind === 'text') {<span>{{ seg.text }}</span>} @else {
                <button
                  type="button"
                  class="cite"
                  [class.on]="seg.source.id === store.selectedSourceId()"
                  (mouseenter)="store.selectSource(seg.source.id)"
                  (focus)="store.selectSource(seg.source.id)"
                  (click)="store.selectSource(seg.source.id)"
                  [attr.aria-label]="'Source ' + seg.source.id"
                >{{ seg.source.id }}</button>
              }
            }
          </p>

          @if (sources().length > 0) {
            <p class="label">Evidence · top {{ sources().length }}</p>
            <ul class="evidence">
              @for (source of sources(); track source.id) {
                <li>
                  <button
                    type="button"
                    class="source"
                    [class.on]="source.id === store.selectedSourceId()"
                    (mouseenter)="store.selectSource(source.id)"
                    (focus)="store.selectSource(source.id)"
                    (click)="store.selectSource(source.id)"
                  >
                    <span class="source-head">
                      <span><b>[{{ source.id }}]</b> {{ source.file }} · {{ lineLabel(source) }}</span>
                      <span class="score">{{ source.score.toFixed(2) }}</span>
                    </span>
                    <!-- Score bar: width = score as a percentage. -->
                    <span class="bar"><span [style.width.%]="source.score * 100"></span></span>
                  </button>
                </li>
              }
            </ul>
          } @else {
            <p class="hint">
              Evidence cards appear here once the backend returns sources with each answer
              (the next backend step, docs/ui-design.md section 7.1).
            </p>
          }
        }
      }
    }
  `,
  styles: `
    :host {
      display: block;
      max-width: 680px;
    }

    h1 {
      font-weight: 500;
    }

    .intro h1 {
      font-size: 22px;
      margin: 32px 0 8px;
    }

    .intro p {
      color: var(--text-2);
      margin: 0 0 20px;
    }

    .examples {
      display: grid;
      gap: 8px;
      justify-items: start;
    }

    .examples button,
    .card button {
      border: 1px solid var(--border);
      border-radius: var(--radius);
      background: var(--bg);
      padding: 7px 12px;
      text-align: left;
    }

    .examples button:hover:not(:disabled),
    .card button:hover:not(:disabled) {
      border-color: var(--accent);
      color: var(--accent);
    }

    .label {
      margin: 0 0 6px;
      font-size: 11px;
      color: var(--muted);
    }

    .question {
      font-size: 18px;
      margin: 0 0 22px;
      line-height: 1.4;
    }

    .status {
      display: flex;
      align-items: center;
      gap: 10px;
      color: var(--text-2);
    }

    /* A small breathing dot while waiting. */
    .pulse {
      width: 10px;
      height: 10px;
      border-radius: 50%;
      background: var(--hit);
      animation: pulse 1.2s ease-in-out infinite;
    }

    @keyframes pulse {
      0%, 100% { opacity: 0.25; transform: scale(0.8); }
      50% { opacity: 1; transform: scale(1); }
    }

    @media (prefers-reduced-motion: reduce) {
      .pulse { animation: none; }
    }

    .card {
      border-radius: 12px;
      padding: 16px 18px;
    }

    .card strong {
      font-weight: 500;
    }

    .card p {
      margin: 6px 0 12px;
      color: var(--text-2);
    }

    .no-match {
      border: 1px dashed var(--border-strong);
    }

    .no-match p {
      margin-bottom: 0;
    }

    .error {
      background: var(--danger-tint);
    }

    .error strong {
      color: var(--danger);
    }

    /* Answer text in serif: "what Cognitia says". pre-line keeps the model's line breaks. */
    .answer-text {
      font-family: var(--font-serif);
      font-size: 17px;
      line-height: 1.75;
      white-space: pre-line;
      margin: 0 0 24px;
    }

    .cite {
      border: none;
      border-radius: 6px;
      background: var(--accent-tint);
      color: var(--accent);
      font-family: var(--font-sans);
      font-size: 11px;
      font-weight: 600;
      padding: 0 6px;
      margin: 0 2px;
      vertical-align: 2px;
    }

    .cite.on {
      background: var(--accent);
      color: var(--bg);
    }

    .evidence {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      gap: 6px;
    }

    .source {
      width: 100%;
      text-align: left;
      border: 1px solid var(--border);
      border-radius: var(--radius);
      background: transparent;
      padding: 8px 10px;
      display: grid;
      gap: 6px;
      font-size: 13px;
    }

    .source.on {
      border-color: var(--accent);
    }

    .source b {
      color: var(--accent);
      font-weight: 600;
    }

    .source-head {
      display: flex;
      justify-content: space-between;
      gap: 12px;
    }

    .score {
      color: var(--text-2);
      font-variant-numeric: tabular-nums;
    }

    .bar {
      height: 3px;
      border-radius: 2px;
      background: var(--surface);
    }

    .bar span {
      display: block;
      height: 3px;
      border-radius: 2px;
      background: var(--hit);
    }

    .hint {
      font-size: 12px;
      color: var(--muted);
    }
  `,
})
export class Answer {
  protected readonly store = inject(ReaderStore);
  protected readonly lineLabel = lineLabel; // so the template can call it

  /** Example questions that match the current sample documents. */
  protected readonly examples = [
    'How does Dependency Injection work in Spring?',
    'What is Docker?',
    'What is RAG?',
  ];

  protected readonly sources = computed(() => this.store.selected()?.sources ?? []);

  /**
   * Split the answer into text and citation chips.
   * "Spring injects them [2]." -> text "Spring injects them ", chip 2, text "."
   * A number only becomes a chip if a source with that id exists; otherwise it stays text.
   */
  protected readonly segments = computed<Segment[]>(() => {
    const answer = this.store.selected()?.answer?.trim() ?? '';
    const byId = new Map(this.sources().map((s) => [s.id, s]));
    const segments: Segment[] = [];
    let last = 0;

    for (const match of answer.matchAll(/\[(\d+)\]/g)) {
      const source = byId.get(Number(match[1]));
      if (!source) {
        continue; // not a known source: leave it inside the text
      }
      if (match.index > last) {
        segments.push({ kind: 'text', text: answer.slice(last, match.index) });
      }
      segments.push({ kind: 'cite', source });
      last = match.index + match[0].length;
    }
    if (last < answer.length) {
      segments.push({ kind: 'text', text: answer.slice(last) });
    }
    return segments;
  });
}
