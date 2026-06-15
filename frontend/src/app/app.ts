import { Component } from '@angular/core';
import { RouterOutlet, RouterLink } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink],
  template: `
    <header class="brand">
      <a routerLink="/" class="brand__logo">☕ Tunisian Rami · قهوة الرامي</a>
    </header>
    <main class="page">
      <router-outlet />
    </main>
  `,
  styleUrl: './app.css',
})
export class App {}
