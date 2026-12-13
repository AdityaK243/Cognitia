import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withFetch } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { routes } from './app.routes';

// App-wide setup, like a Spring @Configuration class: each provider registers
// something that components and services can inject.
export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // HttpClient, used by AskService to call the Spring backend.
    // withFetch() uses the browser's modern fetch() API under the hood.
    provideHttpClient(withFetch()),
  ],
};
