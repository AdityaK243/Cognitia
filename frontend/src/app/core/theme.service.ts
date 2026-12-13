import { Injectable, effect, signal } from '@angular/core';

export type Theme = 'light' | 'dark';

const STORAGE_KEY = 'cognitia.theme';

// Owns the light/dark choice. The colors themselves live in styles.css;
// this service only switches the class on <html> and remembers the choice.
@Injectable({ providedIn: 'root' })
export class ThemeService {
  // index.html already set the right class before Angular started, so read it back from there.
  readonly theme = signal<Theme>(
    document.documentElement.classList.contains('theme-dark') ? 'dark' : 'light',
  );

  constructor() {
    // effect() re-runs whenever a signal it reads changes: here, every time the theme changes.
    effect(() => {
      const theme = this.theme();
      const root = document.documentElement.classList;
      root.toggle('theme-dark', theme === 'dark');
      root.toggle('theme-light', theme === 'light');
      localStorage.setItem(STORAGE_KEY, theme);
    });
  }

  toggle(): void {
    this.theme.update((t) => (t === 'dark' ? 'light' : 'dark'));
  }
}
