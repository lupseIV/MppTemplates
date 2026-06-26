import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { provideHttpClient, withFetch } from '@angular/common/http';

import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // withFetch() uses the Fetch API — withCredentials is set per-request in ApiService
    // No interceptor needed — the JWT HTTP-only cookie is handled by the browser automatically
    provideHttpClient(withFetch())
  ]
};
