// Frontend settings that mirror backend values.

/**
 * Minimum cosine similarity for a chunk to count as relevant.
 * Must match rag.min-score in the backend's application.properties.
 * Used only for drawing the threshold ring on the map.
 * (Later the backend can send it, so the two can't drift apart.)
 */
export const MIN_SCORE = 0.58; // changed from 0.65 after the retrieval eval

/** How many past questions the research trail keeps in the browser. */
export const MAX_TRAIL_ENTRIES = 50;
