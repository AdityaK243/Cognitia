import { Routes } from '@angular/router';

// Browser URL -> page component (like @GetMapping, but for screens).
// loadComponent = lazy loading: a page's code is downloaded only when first visited.
export const routes: Routes = [
  {
    path: '',
    title: 'Cognitia',
    loadComponent: () => import('./features/reader/reader-page').then((m) => m.ReaderPage),
  },
  {
    path: 'documents',
    title: 'Documents · Cognitia',
    loadComponent: () => import('./features/documents/documents-page').then((m) => m.DocumentsPage),
  },
  // Any unknown URL goes back to the Reader.
  { path: '**', redirectTo: '' },
];
