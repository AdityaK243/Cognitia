import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { AskService } from './ask.service';
import { AskResponse, EntryStatus, PaneView, TrailEntry } from './models';
import { MAX_TRAIL_ENTRIES } from './app-settings';

const STORAGE_KEY = 'cognitia.trail';

/**
 * The Reader's state, in one place.
 *
 * Every component reads from here instead of passing data up and down.
 * All state is signals: when a signal changes, every component that reads it
 * re-renders. This is also how linked highlighting works: the citation chip,
 * evidence card, document line and map dot all read `selectedSourceId`.
 */
@Injectable({ providedIn: 'root' })
export class ReaderStore {
  private readonly askService = inject(AskService);

  // ---- State ----

  /** The research trail, newest first. Restored from the browser on start. */
  readonly entries = signal<TrailEntry[]>(loadTrail());

  /** Which trail entry the Reader is showing. */
  readonly selectedId = signal<string | null>(this.entries()[0]?.id ?? null);

  /** Which source [n] is highlighted (null = none). */
  readonly selectedSourceId = signal<number | null>(null);

  /** What the right pane shows. Kept while browsing the trail. */
  readonly paneView = signal<PaneView>('document');

  // ---- Derived state (computed = recalculated automatically when its inputs change) ----

  /** The full entry for `selectedId`, or null. */
  readonly selected = computed(() => {
    const id = this.selectedId();
    return this.entries().find((e) => e.id === id) ?? null;
  });

  /** True while any question is waiting for the backend. */
  readonly busy = computed(() => this.entries().some((e) => e.status === 'loading'));

  constructor() {
    // Save the trail whenever it changes. Questions still loading are skipped:
    // after a page reload their request is gone, so they could never finish.
    effect(() => {
      const toSave = this.entries().filter((e) => e.status !== 'loading');
      localStorage.setItem(STORAGE_KEY, JSON.stringify(toSave));
    });
  }

  // ---- Actions ----

  /** Ask a new question: add it to the trail, show it, call the backend. */
  ask(rawQuestion: string): void {
    const question = rawQuestion.trim();
    if (!question || this.busy()) {
      return; // ignore empty input, and one question at a time (Ollama answers one by one)
    }

    const entry: TrailEntry = {
      id: crypto.randomUUID(),
      question,
      askedAt: Date.now(),
      status: 'loading',
    };

    // Newest first, and cap the trail length.
    this.entries.update((list) => [entry, ...list].slice(0, MAX_TRAIL_ENTRIES));
    this.select(entry.id);
    this.send(entry.id, question);
  }

  /** Ask a failed question again, keeping its place in the trail. */
  retry(id: string): void {
    const entry = this.entries().find((e) => e.id === id);
    if (!entry || this.busy()) {
      return;
    }
    this.patch(id, { status: 'loading', errorMessage: undefined });
    this.send(id, entry.question);
  }

  select(id: string): void {
    this.selectedId.set(id);
    // Highlight the best source of the newly selected answer, if it has any.
    const entry = this.entries().find((e) => e.id === id);
    this.selectedSourceId.set(entry?.sources?.[0]?.id ?? null);
  }

  selectSource(sourceId: number): void {
    this.selectedSourceId.set(sourceId);
  }

  setPaneView(view: PaneView): void {
    this.paneView.set(view);
  }

  clearTrail(): void {
    if (this.busy()) {
      return;
    }
    this.entries.set([]);
    this.selectedId.set(null);
    this.selectedSourceId.set(null);
  }

  // ---- Helpers ----

  private send(id: string, question: string): void {
    this.askService.ask(question).subscribe({
      next: (response) => {
        const sources = response.sources ?? [];
        this.patch(id, {
          status: classify(response),
          answer: response.answer,
          sources,
        });
        // Highlight the best source if this answer is still the one on screen.
        if (this.selectedId() === id) {
          this.selectedSourceId.set(sources[0]?.id ?? null);
        }
      },
      error: (err: HttpErrorResponse) => {
        this.patch(id, { status: 'error', errorMessage: errorMessageFor(err) });
      },
    });
  }

  /** Update some fields of one entry, immutably (a new array and a new object). */
  private patch(id: string, changes: Partial<TrailEntry>): void {
    this.entries.update((list) => list.map((e) => (e.id === id ? { ...e, ...changes } : e)));
  }
}

/**
 * Decide whether an answer found anything in the documents.
 * Preferred: the backend's `matched` flag (planned, docs/ui-design.md 7.1).
 * Until then: the backend answers exactly "I don't know" when no chunk passes the threshold.
 */
function classify(response: AskResponse): EntryStatus {
  if (response.matched !== undefined) {
    return response.matched ? 'answered' : 'no-match';
  }
  const hasSources = (response.sources?.length ?? 0) > 0;
  return !hasSources && isIDontKnow(response.answer) ? 'no-match' : 'answered';
}

/** "I don't know", "I don't know." and "I dont know" all count. */
function isIDontKnow(answer: string): boolean {
  const normalized = answer.toLowerCase().replace(/[^a-z ]/g, '').trim();
  return normalized === 'i dont know';
}

/** Turn an HTTP error into a message a user can act on. */
function errorMessageFor(err: HttpErrorResponse): string {
  if (err.status === 503) {
    // GlobalExceptionHandler maps AiServiceException (Ollama unreachable or failing) to 503.
    return "Cognitia can't reach the AI service right now. Check that Ollama is running, then try again.";
  }
  if (err.status === 0 || err.status === 504 || err.status === 502) {
    // 0 = no response at all; 502/504 = the dev proxy couldn't reach Spring.
    return "Cognitia's server isn't responding. Check that the Spring app is running on port 8080.";
  }
  return 'Something went wrong while answering. Try again.';
}

/** Read the saved trail; anything broken or missing just means an empty trail. */
function loadTrail(): TrailEntry[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    const parsed = raw ? (JSON.parse(raw) as TrailEntry[]) : [];
    return Array.isArray(parsed) ? parsed.filter((e) => e.status !== 'loading') : [];
  } catch {
    return [];
  }
}
