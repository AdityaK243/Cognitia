# Cognitia: UI design (final)

> Status: **Designed** (finalised 2026-12-13). Build is planned for **Phase 7 (Angular)**.
> This document is the reference for the frontend and for the backend APIs the frontend needs.

---

## 1. Design identity

Cognitia is **not a chat app**. A chatbot hides how it got an answer. A RAG system *has* the evidence
(chunks, source files, similarity scores), so the UI is built around showing it.

**Principle: "Cognitia shows its work."** Every answer comes with:
1. **Where** it came from: numbered citations that point to exact lines in a document.
2. **How** it was found: a map of the knowledge base showing the question and its nearest chunks.

---

## 2. Decisions

| Area | Decision | Why |
|---|---|---|
| Main screen | **Evidence Reader**: answer + citations + source document | Builds trust: every claim can be checked |
| Retrieval view | **Knowledge Constellation**, shown in the right pane | Makes vector search visible; a distinctive demo feature |
| Switching | Right pane toggles **Document / Map** | The answer stays visible while you see how it was found |
| History | **Research trail**: past questions as standalone cards | Each question stands alone (not a chat thread), and the trail is easy to revisit |
| Theme | **Light by default + dark toggle** | Reader reads best in light, Constellation looks best in dark |
| Accent color | **Teal** | Calm and "scientific", and works in both themes |
| Answer font | Serif for answer text, sans-serif for UI | Separates "what Cognitia says" from the app's controls |

---

## 3. Screen layout

```
┌──────────────────────────────────────────────────────────────────────────────┐
│ ◎ Cognitia   [ 🔍 Ask about your documents...                ]  Documents  ☾ │  ← top bar
├─────────────┬──────────────────────────────┬─────────────────────────────────┤
│ Research    │ Answer                        │ spring.txt     [Document | Map] │
│ trail       │                               │                                 │
│             │ Dependency Injection is a     │  1  Spring Boot is a Java ...   │
│ ┌─────────┐ │ design pattern Spring uses    │  3  Spring Boot reduces ...     │
│ │How does │ │ heavily [1]. Instead of       │  5  Spring Boot provides ...    │
│ │DI work? │ │ classes creating their own    │▌ 7  Dependency Injection is ... │ ← cited
│ │spring   │ │ dependencies, Spring injects  │▌ 9  It allows Spring to ...     │ ← cited
│ │0.89     │ │ them [2]. Loose coupling and  │▌11  Dependency Injection ...    │ ← cited
│ └─────────┘ │ testability [3].              │ 13  Spring Boot supports ...    │
│ ┌─────────┐ │                               │                                 │
│ │What is  │ │ Evidence · top 3 of 27        │                                 │
│ │Docker?  │ │ ┌───────────────────────────┐ │                                 │
│ └─────────┘ │ │[1] spring.txt · line 7 .89│ │                                 │
│ ┌─────────┐ │ │    ██████████████████░░   │ │                                 │
│ │What is  │ │ └───────────────────────────┘ │                                 │
│ │K8s?     │ │ [2] ...  [3] ...              │                                 │
│ │no match │ │                               │                                 │
│ └─────────┘ │                               │                                 │
└─────────────┴──────────────────────────────┴─────────────────────────────────┘
   ~130px              flexible                         flexible
```

### 3.1 Top bar
- Logo + name, the **question bar**, a **Documents** link (upload/manage, Phase 3), and the **theme toggle** (moon/sun).

### 3.2 Left: Research trail
- One card per past question: question text, top source file, top score.
- Questions with no match show **"no match"**.
- Clicking a card reopens that question in the Reader. The selected card is highlighted with the teal tint.

### 3.3 Middle: Answer
- Answer text in serif, with **citation chips** `[1] [2] [3]` after the sentences they support.
- **Evidence cards** below: `[n] file · line N`, the score, and a score bar.
- Caption: "Evidence · top K of N chunks".

### 3.4 Right: Document / Map
- **Document**: the source file with line numbers. Cited lines are emphasised, and the *selected* citation's line gets the teal highlight.
- **Map** (the Constellation), described in section 4.
- The segmented control `[Document | Map]` switches between them. The choice is kept while browsing the trail.

### 3.5 Linked highlighting
Hovering or clicking any of these highlights **all three together**:
citation chip `[n]` ↔ evidence card `[n]` ↔ document line.

---

## 4. Knowledge Constellation (Map view)

- Every chunk is a **dot**, grouped into clusters by source file, with the file name labelled above each cluster.
- The **question** is a larger teal dot.
- **Lines** go from the question to its top-K chunks: thicker means a better score.
- A **dashed ring** around the question shows the `min-score` threshold (0.65). Chunks outside it are not used.
- Matched dots are teal, all others neutral gray. Hovering a dot shows its file and text.
- No-match questions show the question dot and the ring with **no lines**. This explains "I don't know" visually.

> Note: dot positions need 2D coordinates for each chunk (768-dimension embeddings reduced to x/y).
> Until that exists, the Map can be built with layout by file cluster only. See section 7.

---

## 5. States

| State | What the user sees |
|---|---|
| **Empty** (first visit) | The question bar plus an invitation: "Ask anything about your documents", and a few example questions |
| **Loading** | Question appears in the trail immediately; the answer area shows "Searching your documents…" then "Writing the answer…" |
| **Answer** | As in section 3 |
| **No match** (list from `search()` is empty) | "Not in your documents" card: "No passage scored above 0.65, so Cognitia didn't ask the model." Document pane: "Nothing to show"; Map: ring with no lines |
| **Error** (AI service down, HTTP 503) | "Cognitia can't reach the AI service right now. Try again in a moment." The question stays in the trail so it can be retried |

---

## 6. Theme

Two themes, one accent. Values come from the teal and gray ramps.

| Token | Light | Dark |
|---|---|---|
| Background | `#FFFFFF` | `#0F1517` |
| Surface (rail, inputs) | `#F6F6F3` | `#172022` |
| Border | black 10% | white 10% |
| Text | `#1F1F1E` | `#ECEBE6` |
| Secondary text | `#5F5E5A` | `#B4B2A9` |
| Accent (text, icons) | `#0F6E56` | `#5DCAA5` |
| Accent tint (chips, selection) | `#E1F5EE` | `#0B3D33` |
| Matched dot / score bar | `#1D9E75` | `#5DCAA5` |
| Unmatched dot | `#C9C7BE` | `#3A403F` |

- Theme is stored in `localStorage` and defaults to the system preference on first visit.
- Implemented as CSS custom properties on a root class (`.theme-light` / `.theme-dark`), so components never hardcode colors.

---

## 7. What the backend must provide

The UI drives these API changes. Each is planned in a backend phase.

| # | API | Used by | Phase |
|---|---|---|---|
| 1 | `POST /ai/ask` returns **sources** (see below) | Citations, evidence cards, highlighting | **Phase 2** (source metadata on chunks) |
| 2 | `GET /documents/{name}`: full text with line numbers | Document pane | Phase 3 |
| 3 | `GET /documents`: list of documents | Documents page | Phase 3 |
| 4 | Question history: store and list past questions | Research trail | Phase 4 (PostgreSQL) |
| 5 | `GET /map`: 2D coordinates for each chunk | Constellation | Stretch goal (after Phase 4) |

### 7.1 Target `POST /ai/ask` response

```json
{
  "answer": "Dependency Injection is a design pattern Spring uses heavily [1]. ...",
  "sources": [
    { "id": 1, "file": "spring.txt", "line": 7,  "text": "Dependency Injection is a design pattern used heavily in Spring Framework.", "score": 0.89 },
    { "id": 2, "file": "spring.txt", "line": 9,  "text": "It allows Spring to inject dependencies into classes instead of creating them manually.", "score": 0.84 },
    { "id": 3, "file": "spring.txt", "line": 11, "text": "Dependency Injection improves loose coupling and testability.", "score": 0.81 }
  ],
  "matched": true
}
```

- `sources` is ordered best-first, and `id` matches the `[n]` numbers in the prompt context (already numbered in Phase 2).
- `matched: false` with an empty `sources` list means the no-match state. The UI should not rely on the answer text being "I don't know".
- Scores above are illustrative.

---

## 8. Angular structure (Phase 7 plan)

```
src/app/
├── core/
│   ├── api/ask.service.ts           ← POST /ai/ask
│   ├── api/document.service.ts      ← GET /documents, /documents/{name}
│   └── theme/theme.service.ts       ← light/dark, localStorage
├── features/
│   ├── reader/
│   │   ├── reader-page.component    ← layout: trail | answer | right pane
│   │   ├── answer.component         ← answer text + citation chips
│   │   ├── evidence-list.component  ← evidence cards
│   │   ├── document-pane.component  ← lines + highlighting
│   │   └── constellation.component  ← SVG map
│   ├── trail/trail.component        ← research trail
│   └── documents/documents-page     ← upload + list (Phase 3 API)
└── shared/
    └── citation-chip.component
```

- **Standalone components** and **signals** for state, e.g. `selectedQuestion`, `selectedSource`, `paneView` ('doc' | 'map').
- Linked highlighting works through one shared `selectedSource` signal, which every component reads.
- In development, Angular runs on `localhost:4200` and Spring on `8080`: use the Angular dev proxy (`proxy.conf.json`) to avoid CORS during development.

---

## 9. Out of scope for now

- Streaming answers word by word (possible later with Ollama `stream: true` and Server-Sent Events).
- Mobile layout. Desktop first, and the three columns can stack on small screens later.
- Login screen (Phase 6).
