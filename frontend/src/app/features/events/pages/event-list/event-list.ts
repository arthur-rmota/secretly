import { Component } from '@angular/core';

@Component({
  selector: 'app-event-list',
  template: `
    <main>
      <h1>Meus eventos</h1>
      <p>Bem-vindo ao Secretly!</p>
    </main>
  `,
  styles: `
    main {
      max-width: var(--container-max-width);
      margin: 0 auto;
      padding: var(--spacing-xl);
    }

    p {
      color: var(--color-text-secondary);
      margin-top: var(--spacing-sm);
    }
  `,
})
export class EventList {}