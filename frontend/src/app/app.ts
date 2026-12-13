import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { ReaderStore } from './core/reader.store';
import { ThemeService } from './core/theme.service';

// The app shell: the top bar (logo, question bar, Documents link, theme toggle)
// plus <router-outlet>, where the current page (Reader or Documents) is shown.
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  protected readonly store = inject(ReaderStore);
  protected readonly theme = inject(ThemeService);
  private readonly router = inject(Router);

  /** What's typed in the question bar. */
  protected readonly draft = signal('');

  protected submit(event: Event): void {
    event.preventDefault(); // stop the browser's default form submit (a full page reload)
    const question = this.draft();
    if (!question.trim() || this.store.busy()) {
      return;
    }
    this.store.ask(question);
    this.draft.set('');
    // Asking from the Documents page jumps back to the Reader to show the answer.
    this.router.navigateByUrl('/');
  }
}
