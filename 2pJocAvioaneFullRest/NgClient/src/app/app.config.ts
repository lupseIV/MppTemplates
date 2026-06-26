import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { provideHttpClient, withFetch } from '@angular/common/http';

import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // withFetch() uses the Fetch API instead of XMLHttpRequest — required in Angular 21
    provideHttpClient(withFetch())
    // NOTE: WebSocketService uses @stomp/stompjs directly — no Angular provider needed
  ]
};
