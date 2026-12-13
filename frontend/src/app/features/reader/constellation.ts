import { Component, computed, inject } from '@angular/core';
import { ReaderStore } from '../../core/reader.store';
import { MIN_SCORE } from '../../core/app-settings';
import { Source } from '../../core/models';
import { lineLabel } from '../../core/format';

/** A source placed on the map. */
interface Dot {
  source: Source;
  x: number;
  y: number;
  labelX: number;
  labelY: number;
  lineWidth: number;
}

// Drawing area (SVG units; the SVG scales to the pane width).
const WIDTH = 400;
const HEIGHT = 340;
const CX = WIDTH / 2;
const CY = HEIGHT / 2;
const RING_RADIUS = 140;
// Distance from the centre = (1 - score) * SCALE, so the ring sits exactly at MIN_SCORE.
// Example: score 0.89 -> 0.11 * 400 = 44 units from the question; MIN_SCORE 0.65 -> 140 (the ring).
const SCALE = RING_RADIUS / (1 - MIN_SCORE);

// Right pane, "Map" view: the Knowledge Constellation.
// The question sits in the centre; each source is a dot whose distance shows its score.
//
// This version draws only the matched chunks, because that's what the backend sends.
// The full map (every chunk in the knowledge base) needs 2D coordinates for each chunk
// from the backend: a planned stretch goal (docs/ui-design.md, section 7).
@Component({
  selector: 'app-constellation',
  template: `
    @let entry = store.selected();

    @if (!entry || entry.status === 'loading') {
      <p class="placeholder">The map shows how close each passage is to your question.</p>
    } @else if (entry.status === 'error') {
      <p class="placeholder">Nothing to map for a failed question.</p>
    } @else if (entry.status === 'answered' && dots().length === 0) {
      <p class="placeholder">The map appears once the backend returns sources with each answer.</p>
    } @else {
      <svg [attr.viewBox]="'0 0 ' + width + ' ' + height" role="img" [attr.aria-label]="ariaLabel()">
        <!-- Threshold ring: chunks outside it are not used. -->
        <circle class="ring" [attr.cx]="cx" [attr.cy]="cy" [attr.r]="ringRadius" />
        <text class="ring-label" [attr.x]="cx" [attr.y]="cy - ringRadius - 8" text-anchor="middle">
          min-score {{ minScore }}
        </text>

        <!-- Lines first, so the dots are drawn on top of them. Thicker = better score. -->
        @for (dot of dots(); track dot.source.id) {
          <line class="link" [attr.x1]="cx" [attr.y1]="cy" [attr.x2]="dot.x" [attr.y2]="dot.y"
                [attr.stroke-width]="dot.lineWidth" />
        }

        @for (dot of dots(); track dot.source.id) {
          <g
            class="dot"
            [class.on]="dot.source.id === store.selectedSourceId()"
            (mouseenter)="store.selectSource(dot.source.id)"
            (click)="store.selectSource(dot.source.id)"
          >
            <!-- The native tooltip shows the chunk on hover. -->
            <title>{{ dot.source.file }}, {{ lineLabel(dot.source) }}: {{ dot.source.text }}</title>
            <circle [attr.cx]="dot.x" [attr.cy]="dot.y" r="14" class="hit-area" />
            <circle [attr.cx]="dot.x" [attr.cy]="dot.y" class="chunk"
                    [attr.r]="dot.source.id === store.selectedSourceId() ? 9 : 6" />
            <text [attr.x]="dot.labelX" [attr.y]="dot.labelY" text-anchor="middle" dominant-baseline="middle">
              [{{ dot.source.id }}]
            </text>
          </g>
        }

        <!-- The question itself, in the centre. -->
        <circle class="question" [attr.cx]="cx" [attr.cy]="cy" r="9" />
        <text class="question-label" [attr.x]="cx" [attr.y]="cy + 26" text-anchor="middle">your question</text>
      </svg>

      @if (entry.status === 'no-match') {
        <p class="caption">No passage falls inside the ring, so Cognitia said it doesn't know instead of guessing.</p>
      } @else {
        <p class="caption">
          Closer to the centre means more similar. Only passages inside the dashed ring
          ({{ minScore }}) are used. Hover a dot to read it.
        </p>
      }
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

    svg {
      display: block;
      width: 100%;
      max-width: 520px;
      margin: 0 auto;
    }

    .ring {
      fill: none;
      stroke: var(--hit);
      stroke-width: 1.2;
      stroke-dasharray: 4 4;
      opacity: 0.8;
    }

    .ring-label,
    .question-label {
      font-size: 11px;
      fill: var(--muted);
    }

    .question-label {
      fill: var(--text);
      font-size: 12px;
    }

    .link {
      stroke: var(--hit);
      opacity: 0.7;
    }

    .question {
      fill: var(--accent);
    }

    .dot {
      cursor: pointer;
    }

    /* Invisible bigger circle so small dots are easy to hover. */
    .hit-area {
      fill: transparent;
    }

    .chunk {
      fill: var(--hit);
      stroke: var(--bg);
      stroke-width: 2;
    }

    .dot.on .chunk {
      stroke: var(--accent);
      stroke-width: 2;
    }

    .dot text {
      font-size: 11px;
      font-weight: 600;
      fill: var(--accent);
    }

    .caption {
      font-size: 12px;
      color: var(--muted);
      text-align: center;
      margin: 8px 12px 0;
    }
  `,
})
export class Constellation {
  protected readonly store = inject(ReaderStore);
  protected readonly lineLabel = lineLabel; // so the template can call it

  // Constants exposed to the template.
  protected readonly width = WIDTH;
  protected readonly height = HEIGHT;
  protected readonly cx = CX;
  protected readonly cy = CY;
  protected readonly ringRadius = RING_RADIUS;
  protected readonly minScore = MIN_SCORE;

  /**
   * Place each source around the question.
   * - Distance comes from the score (closer = more similar).
   * - Angle groups sources by file: each file gets its own direction,
   *   and sources from the same file fan out around it.
   */
  protected readonly dots = computed<Dot[]>(() => {
    const sources = this.store.selected()?.sources ?? [];
    const files = [...new Set(sources.map((s) => s.file))];
    const fileAngleStep = (2 * Math.PI) / Math.max(files.length, 1);
    const fanStep = (38 * Math.PI) / 180; // 38 degrees between sources of the same file

    return sources.map((source, index) => {
      const fileIndex = files.indexOf(source.file);
      const sameFile = sources.filter((s) => s.file === source.file);
      const position = sameFile.indexOf(source);
      // Centre the fan on the file's direction: offsets like -1, 0, +1 for three sources.
      const fanOffset = (position - (sameFile.length - 1) / 2) * fanStep;
      const angle = -Math.PI / 2 + fileIndex * fileAngleStep + fanOffset; // -90 deg = straight up

      // Never closer than 24 units, so a perfect score doesn't sit on top of the question.
      const distance = Math.max(24, (1 - source.score) * SCALE);
      const x = CX + distance * Math.cos(angle);
      const y = CY + distance * Math.sin(angle);
      const labelDistance = distance + 18;

      return {
        source,
        x,
        y,
        labelX: CX + labelDistance * Math.cos(angle),
        labelY: CY + labelDistance * Math.sin(angle),
        lineWidth: Math.max(1, 3 - index * 0.7), // best source = thickest line
      };
    });
  });

  protected readonly ariaLabel = computed(() => {
    const count = this.dots().length;
    return count === 0
      ? 'Map: no passage inside the similarity threshold'
      : `Map: ${count} passages inside the similarity threshold around your question`;
  });
}
