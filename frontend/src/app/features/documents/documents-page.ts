import { Component } from '@angular/core';

// Documents page: a placeholder until the backend can upload and list documents (Phase 3).
@Component({
  selector: 'app-documents-page',
  template: `
    <div class="wrap">
      <h1>Your documents</h1>
      <p>
        Uploading and managing documents (PDF, DOCX, TXT) arrives in Phase 3, together with
        the backend endpoints to upload and list them.
      </p>
      <div class="card">
        <strong>For now</strong>
        <p>
          Cognitia reads the <code>.txt</code> files in
          <code>src/main/resources/documents</code> when the Spring app starts.
          Add or edit a file there and restart the backend to include it.
        </p>
      </div>
    </div>
  `,
  styles: `
    .wrap {
      max-width: 640px;
      margin: 0 auto;
      padding: 40px 24px;
    }

    h1 {
      font-size: 22px;
      font-weight: 500;
      margin: 0 0 8px;
    }

    p {
      color: var(--text-2);
    }

    .card {
      border: 1px dashed var(--border-strong);
      border-radius: 12px;
      padding: 16px 18px;
      margin-top: 20px;
    }

    .card strong {
      font-weight: 500;
    }

    .card p {
      margin: 6px 0 0;
    }

    code {
      font-family: var(--font-mono);
      font-size: 12px;
      background: var(--surface);
      padding: 1px 5px;
      border-radius: 4px;
    }
  `,
})
export class DocumentsPage {}
