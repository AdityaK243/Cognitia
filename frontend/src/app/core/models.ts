// Data shapes shared by the whole frontend.
// TypeScript interfaces describe the JSON; they exist only at compile time.

/** Body of POST /ai/ask. Mirrors the Java AskRequest DTO. */
export interface AskRequest {
  question: string;
}

/**
 * One retrieved chunk used as evidence for an answer.
 * Sent by the backend since the sources change (docs/ui-design.md, section 7.1).
 */
export interface Source {
  id: number;      // matches the [n] number used in the answer and prompt context
  file: string;    // e.g. "spring.txt"
  line: number;    // first line of the chunk in that file
  endLine?: number; // last line (chunks can span several lines); optional for older backends
  text: string;    // the chunk text
  score: number;   // cosine similarity, 0..1
}

/**
 * Response of POST /ai/ask.
 * `sources` and `matched` are optional so the UI still works with an older
 * backend that only sends `answer`.
 */
export interface AskResponse {
  answer: string;
  sources?: Source[];
  matched?: boolean;
}

/** Where a question is in its life cycle. Drives which state the answer area shows. */
export type EntryStatus = 'loading' | 'answered' | 'no-match' | 'error';

/** One card in the research trail: a question and what happened to it. */
export interface TrailEntry {
  id: string;
  question: string;
  askedAt: number;        // epoch millis, for ordering
  status: EntryStatus;
  answer?: string;
  sources?: Source[];
  errorMessage?: string;
}

/** Which view the right pane shows. */
export type PaneView = 'document' | 'map';
