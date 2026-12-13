import { Source } from './models';

// Small display helpers for sources.

/** Last line of a source; falls back to `line` if the backend didn't send endLine. */
function endOf(source: Source): number {
  return source.endLine ?? source.line;
}

/** "line 7" or "lines 7–11": for evidence cards and tooltips. */
export function lineLabel(source: Source): string {
  const end = endOf(source);
  return end > source.line ? `lines ${source.line}–${end}` : `line ${source.line}`;
}

/** "7" or "7–11": for the compact line-number column. */
export function lineRange(source: Source): string {
  const end = endOf(source);
  return end > source.line ? `${source.line}–${end}` : `${source.line}`;
}
