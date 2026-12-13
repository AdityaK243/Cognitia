// Data shapes shared by the whole frontend.
// TypeScript interfaces describe the JSON; they exist only at compile time.

/** Body of POST /ai/ask. Mirrors the Java AskRequest DTO. */
export interface AskRequest {
  question: string;
}

/**
 * One retrieved chunk used as evidence for an answer.
 * Planned backend change (docs/ui-design.md, section 7.1): not sent by the backend yet.
 */
export interface Source {
  id: number;      // matches the [n] number used in the answer and prompt context
  file: string;    // e.g. "spring.txt"
  line: number;    // line number in that file
  text: string;    // the chunk text
  score: number;   // cosine similarity, 0..1
}

/**
 * Response of POST /ai/ask.
 * Today the backend only sends `answer`. `sources` and `matched` are optional
 * so the UI works now and lights up automatically once the backend adds them.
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
