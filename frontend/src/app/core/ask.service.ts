import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { AskRequest, AskResponse } from './models';

// Talks to the Spring backend. Like a Spring @Service: one job, injected where needed.
@Injectable({ providedIn: 'root' }) // 'root' = one shared instance for the whole app (a singleton)
export class AskService {
  private readonly http = inject(HttpClient);

  // A relative URL: in development, the Angular dev server forwards /ai/... to
  // http://localhost:8080 (see proxy.conf.json), so no CORS setup is needed.
  private readonly askUrl = '/ai/ask';

  ask(question: string): Observable<AskResponse> {
    const body: AskRequest = { question };
    return this.http.post<AskResponse>(this.askUrl, body);
  }
}
