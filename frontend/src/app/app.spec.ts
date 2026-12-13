import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { App } from './app';
import { ReaderStore } from './core/reader.store';

// Tests for the shell and the store's answer classification.
// provideHttpClientTesting() replaces real HTTP with a fake we control: no backend needed.
describe('App', () => {
  beforeEach(async () => {
    localStorage.clear(); // each test starts with an empty research trail
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  it('creates the app and shows the brand', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.brand')?.textContent).toContain('Cognitia');
  });

  it('marks an answer as answered', () => {
    const store = TestBed.inject(ReaderStore);
    const http = TestBed.inject(HttpTestingController);

    store.ask('What is Docker?');
    expect(store.selected()?.status).toBe('loading');

    // Answer the pending request with today's backend shape (answer only).
    http.expectOne('/ai/ask').flush({ answer: 'Docker is a containerization platform.' });
    expect(store.selected()?.status).toBe('answered');
    http.verify();
  });

  it('marks "I don\'t know" as no match', () => {
    const store = TestBed.inject(ReaderStore);
    const http = TestBed.inject(HttpTestingController);

    store.ask('What is Kubernetes?');
    http.expectOne('/ai/ask').flush({ answer: "I don't know" });
    expect(store.selected()?.status).toBe('no-match');
  });

  it('prefers the backend matched flag when it is sent', () => {
    const store = TestBed.inject(ReaderStore);
    const http = TestBed.inject(HttpTestingController);

    store.ask('What is Kubernetes?');
    http.expectOne('/ai/ask').flush({ answer: 'Some text', sources: [], matched: false });
    expect(store.selected()?.status).toBe('no-match');
  });

  it('shows a helpful message when the AI service is down (503)', () => {
    const store = TestBed.inject(ReaderStore);
    const http = TestBed.inject(HttpTestingController);

    store.ask('What is Docker?');
    http.expectOne('/ai/ask').flush(
      { error: 'AI service unavailable' },
      { status: 503, statusText: 'Service Unavailable' },
    );
    expect(store.selected()?.status).toBe('error');
    expect(store.selected()?.errorMessage).toContain('Ollama');
  });
});
